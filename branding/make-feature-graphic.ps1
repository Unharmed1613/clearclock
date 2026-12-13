# Google Play feature graphic (Vorstellungsgrafik), 1024x500, one per store language. Needs PowerShell 7 and Chrome.
# Same look as clearnotes\Branding\facebook (Inter, #eaf2f8, navy), with the clock from source\clock.jpg standing free.
# Writes out\feature-graphic-de-DE.png and out\feature-graphic-en-US.png (24 bit, no alpha, as Play requires).
param([string]$Chrome = 'C:\Program Files\Google\Chrome\Application\chrome.exe')
$ErrorActionPreference = 'Stop'
Add-Type -AssemblyName System.Drawing
$out = Join-Path $PSScriptRoot 'out'; New-Item -ItemType Directory -Force $out | Out-Null
$clock = ([Uri](Join-Path $PSScriptRoot 'source\clock.jpg')).AbsoluteUri
$font = ([Uri](Join-Path $PSScriptRoot 'source\Inter.ttf')).AbsoluteUri
$tmp = Join-Path ([IO.Path]::GetTempPath()) "uhr-feature-$PID"; New-Item -ItemType Directory $tmp | Out-Null

$texts = [ordered]@{
  'de-DE' = @{ title = 'Wecker, Timer<br>und Stoppuhr.'; sub = 'Einfach und zuverlässig.' }
  'en-US' = @{ title = 'Alarm, timer<br>and stopwatch.'; sub = 'Simple and reliable.' }
}
try {
  foreach ($lang in $texts.Keys) {
    $t = $texts[$lang]
    # The photo has a white background: multiply drops it and keeps the soft shadow.
    # A second, clipped copy keeps the clock face as bright as in the icon.
    $html = @"
<!doctype html><html lang="$lang"><meta charset="utf-8"><style>
@font-face{font-family:Inter;src:url('$font');font-weight:100 900}
*{margin:0;padding:0;box-sizing:border-box}
html,body{overflow:hidden;background:#eaf2f8}
.canvas{position:relative;width:1024px;height:500px;overflow:hidden;background:#eaf2f8;font-family:Inter,sans-serif}
.text{position:absolute;left:72px;top:0;height:500px;display:flex;flex-direction:column;justify-content:center}
h1{font-size:68px;font-weight:700;letter-spacing:-.04em;line-height:1.08;color:#000d17}
p{font-size:34px;font-weight:500;letter-spacing:-.02em;color:#325c7d;margin-top:20px}
img{position:absolute;left:527px;top:-6px;width:512px;height:512px}
.all{mix-blend-mode:multiply;filter:brightness(1.02);-webkit-mask:radial-gradient(closest-side,#000 88%,transparent)}
.face{clip-path:inset(23.6% 23.4% 23.4% 23.4% round 8%)}
</style><div class="canvas"><div class="text"><h1>$($t.title)</h1><p>$($t.sub)</p></div>
<img class="all" src="$clock"><img class="face" src="$clock"></div></html>
"@
    $page = Join-Path $tmp "$lang.html"; $shot = Join-Path $tmp "$lang.png"
    [IO.File]::WriteAllText($page, $html)
    # Window taller than the canvas, cropped below: headless Chrome can make the viewport smaller than the window.
    $chromeArgs = '--headless=new', '--disable-gpu', '--hide-scrollbars', '--force-device-scale-factor=1', '--window-size=1200,800',
      "--user-data-dir=`"$tmp\profile`"", '--virtual-time-budget=3000', "--screenshot=`"$shot`"", "`"$(([Uri]$page).AbsoluteUri)`""
    Start-Process $Chrome -ArgumentList $chromeArgs -Wait -WindowStyle Hidden
    $src = [Drawing.Bitmap]::new($shot)
    $dst = $src.Clone([Drawing.Rectangle]::new(0, 0, 1024, 500), [Drawing.Imaging.PixelFormat]::Format24bppRgb)
    $file = Join-Path $out "feature-graphic-$lang.png"
    $dst.Save($file, [Drawing.Imaging.ImageFormat]::Png)
    "$([IO.Path]::GetFileName($file))  $($dst.Width)x$($dst.Height)  $($dst.PixelFormat)  $((Get-Item $file).Length) bytes"
    $src.Dispose(); $dst.Dispose()
  }
} finally { Remove-Item -Recurse -Force $tmp -ErrorAction SilentlyContinue }
