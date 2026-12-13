# The Uhr App launcher icon (2026-12-11): the owner's 3D table alarm clock (branding\source\clock.jpg, 1024x1024,
# generated with Gemini in the clearnotes style: navy body, pale face, four hour marks, hands at 10:10).
# Same pipeline as clearnotes\Branding\make-icon.ps1. Needs PowerShell 7 (pwsh).
#
# Writes (paths relative to this script):
#   ..\app\src\main\res\drawable-nodpi\ic_launcher_foreground.png   adaptive icon foreground (432 px = 108 dp, transparent)
#   ..\app\src\main\res\drawable-nodpi\ic_launcher_monochrome.png   themed-icon layer (dark parts as alpha)
#   out\play-icon-512.png                                          Google Play listing icon (full square, Play rounds it)
#   out\clock-icon-512.png                                         preview / website tile (white rounded square)
param([int]$Crop = 830, [int]$Cx = 515, [int]$Cy = 513, [double]$Fill = 0.72)
$ErrorActionPreference = 'Stop'
Add-Type -AssemblyName System.Drawing
Add-Type -ReferencedAssemblies System.Drawing, System.Drawing.Common, System.Drawing.Primitives, System.Private.Windows.GdiPlus, System.Private.Windows.Core -TypeDefinition @'
using System; using System.Drawing; using System.Drawing.Drawing2D; using System.Drawing.Imaging;
public static class UhrIcon {
  static double Cover(int x, int y, double size, double r) {
    if (r <= 0) return 1;
    int hit = 0;
    for (int i = 0; i < 4; i++) for (int j = 0; j < 4; j++) {
      double px = x + (i + 0.5) / 4, py = y + (j + 0.5) / 4;
      double cx = Math.Min(Math.Max(px, r), size - r), cy = Math.Min(Math.Max(py, r), size - r);
      if ((px - cx) * (px - cx) + (py - cy) * (py - cy) <= r * r) hit++;
    }
    return hit / 16.0;
  }
  // mode 0: white rounded tile (radiusFrac; 0 = full square); 1: transparent background (alpha = 1 - whiteness);
  // 2: monochrome (alpha = darkness, white ink). artPx: edge of the crop square, centred in s.
  public static Bitmap Render(string path, int s, double artPx, double radiusFrac, int mode, int cxs, int cys, int crop) {
    using var src = new Bitmap(path);
    double am = (s - artPx) / 2;
    var art = new Bitmap(s, s, PixelFormat.Format32bppArgb);
    using (var g = Graphics.FromImage(art)) {
      g.Clear(Color.White); g.InterpolationMode = InterpolationMode.HighQualityBicubic; g.PixelOffsetMode = PixelOffsetMode.HighQuality;
      g.DrawImage(src, new Rectangle((int)Math.Round(am), (int)Math.Round(am), (int)Math.Round(artPx), (int)Math.Round(artPx)), cxs - crop / 2, cys - crop / 2, crop, crop, GraphicsUnit.Pixel);
    }
    var o = new Bitmap(s, s, PixelFormat.Format32bppArgb); double r = s * radiusFrac;
    for (int y = 0; y < s; y++) for (int x = 0; x < s; x++) {
      Color p = art.GetPixel(x, y);
      int mn = Math.Min(p.R, Math.Min(p.G, p.B));
      double k = Math.Max(0, Math.Min(1, (mn - 236) / 12.0));
      if (mode == 1) { o.SetPixel(x, y, Color.FromArgb((int)Math.Round((1 - k) * 255), p.R, p.G, p.B)); continue; }
      if (mode == 2) {
        double l = 0.2126 * p.R + 0.7152 * p.G + 0.0722 * p.B;
        double a = Math.Max(0, Math.Min(1, (200 - l) / 120.0));
        o.SetPixel(x, y, Color.FromArgb((int)Math.Round(a * 255), 255, 255, 255)); continue;
      }
      double cov = Cover(x, y, s, r);
      if (cov <= 0) { o.SetPixel(x, y, Color.Transparent); continue; }
      o.SetPixel(x, y, Color.FromArgb((int)Math.Round(cov * 255), (int)(p.R + (255 - p.R) * k), (int)(p.G + (255 - p.G) * k), (int)(p.B + (255 - p.B) * k)));
    }
    art.Dispose(); return o;
  }
}
'@
$png = [Drawing.Imaging.ImageFormat]::Png
$out = Join-Path $PSScriptRoot 'out'; New-Item -ItemType Directory -Force $out | Out-Null
$res = Join-Path $PSScriptRoot '..\app\src\main\res\drawable-nodpi'; New-Item -ItemType Directory -Force $res | Out-Null
$src = (Resolve-Path (Join-Path $PSScriptRoot 'source\clock.jpg')).Path

# Android adaptive icon: 108 dp layer, launchers show about the inner 72 dp. The crop square gets $Fill of that.
# clearnotes uses 0.80, but the compact, solid clock looked bigger than the notebook next to it on the phone,
# so the owner asked for it a little smaller (0.72, 2026-12-11). Background stays plain white (drawable\ic_launcher_background.xml).
$fgPx = 432 * 72 / 108 * $Fill
$fg = [UhrIcon]::Render($src, 432, $fgPx, 0, 1, $Cx, $Cy, $Crop); $fg.Save((Join-Path $res 'ic_launcher_foreground.png'), $png); $fg.Dispose()
$mono = [UhrIcon]::Render($src, 432, $fgPx, 0, 2, $Cx, $Cy, $Crop); $mono.Save((Join-Path $res 'ic_launcher_monochrome.png'), $png); $mono.Dispose()
# Google Play: full-bleed 512 square on white; Play applies its own rounded mask.
$play = [UhrIcon]::Render($src, 512, 512, 0, 0, $Cx, $Cy, $Crop); $play.Save((Join-Path $out 'play-icon-512.png'), $png); $play.Dispose()
$tile = [UhrIcon]::Render($src, 512, 512, 0.24, 0, $Cx, $Cy, $Crop); $tile.Save((Join-Path $out 'clock-icon-512.png'), $png); $tile.Dispose()
Get-ChildItem $out, $res | ForEach-Object { "$($_.Name)  $($_.Length) bytes" }
