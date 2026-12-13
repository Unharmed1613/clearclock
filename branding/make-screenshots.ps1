# Google Play phone screenshots, 1080x1920 (9:16, Play allows at most 2:1). Needs PowerShell 7 and Chrome.
# Puts the raw captures from source\screens\<lang>\ on the same background as the feature graphic, with a caption.
# The captures (2026-12-13) come from a Nothing phone, light theme, blue system colour, sample data.
# Writes out\screenshots\<lang>\1-alarm.png ... 5-edit.png (24 bit, no alpha).
param([string]$Chrome = 'C:\Program Files\Google\Chrome\Application\chrome.exe')
$ErrorActionPreference = 'Stop'
Add-Type -AssemblyName System.Drawing
$font = ([Uri](Join-Path $PSScriptRoot 'source\Inter.ttf')).AbsoluteUri
$tmp = Join-Path ([IO.Path]::GetTempPath()) "uhr-shots-$PID"; New-Item -ItemType Directory $tmp | Out-Null
$shots = 'alarm', 'ring', 'timer', 'stopwatch', 'edit'
$captions = [ordered]@{
  'de-DE' = 'Alle Wecker<br>auf einen Blick', 'Zum Beenden<br>einfach wischen', 'Mehrere Timer<br>gleichzeitig', 'Stoppuhr<br>mit Runden', 'Wecker schnell<br>gestellt'
  'en-US' = 'All your alarms<br>at a glance', 'Just swipe<br>to dismiss', 'Several timers<br>at once', 'Stopwatch<br>with laps', 'Set an alarm<br>in seconds'
}
try {
  foreach ($lang in $captions.Keys) {
    $out = Join-Path $PSScriptRoot "out\screenshots\$lang"; New-Item -ItemType Directory -Force $out | Out-Null
    for ($i = 0; $i -lt $shots.Count; $i++) {
      $img = ([Uri](Join-Path $PSScriptRoot "source\screens\$lang\$($shots[$i]).png")).AbsoluteUri
      $html = @"
<!doctype html><html lang="$lang"><meta charset="utf-8"><style>
@font-face{font-family:Inter;src:url('$font');font-weight:100 900}
*{margin:0;padding:0;box-sizing:border-box}
html,body{overflow:hidden;background:#eaf2f8}
.canvas{position:relative;width:1080px;height:1920px;overflow:hidden;background:#eaf2f8;font-family:Inter,sans-serif}
h1{position:absolute;left:0;right:0;top:84px;text-align:center;font-size:84px;font-weight:700;letter-spacing:-.04em;line-height:1.08;color:#000d17}
.phone{position:absolute;left:50%;top:332px;width:690px;margin-left:-345px;border:13px solid #0f304a;border-radius:74px;overflow:hidden;box-shadow:0 24px 60px #0f304a33}
img{display:block;width:100%}
</style><div class="canvas"><h1>$($captions[$lang][$i])</h1><div class="phone"><img src="$img"></div></div></html>
"@
      $page = Join-Path $tmp 'page.html'; $shot = Join-Path $tmp "$lang-$i.png"
      [IO.File]::WriteAllText($page, $html)
      $chromeArgs = '--headless=new', '--disable-gpu', '--hide-scrollbars', '--force-device-scale-factor=1', '--window-size=1280,2200',
        "--user-data-dir=`"$tmp\profile`"", '--virtual-time-budget=3000', "--screenshot=`"$shot`"", "`"$(([Uri]$page).AbsoluteUri)`""
      Start-Process $Chrome -ArgumentList $chromeArgs -Wait -WindowStyle Hidden
      $src = [Drawing.Bitmap]::new($shot)
      $dst = $src.Clone([Drawing.Rectangle]::new(0, 0, 1080, 1920), [Drawing.Imaging.PixelFormat]::Format24bppRgb)
      $file = Join-Path $out "$($i + 1)-$($shots[$i]).png"
      $dst.Save($file, [Drawing.Imaging.ImageFormat]::Png)
      "$lang\$([IO.Path]::GetFileName($file))  $($dst.Width)x$($dst.Height)  $((Get-Item $file).Length) bytes"
      $src.Dispose(); $dst.Dispose()
    }
  }
} finally { Remove-Item -Recurse -Force $tmp -ErrorAction SilentlyContinue }
