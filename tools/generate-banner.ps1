Add-Type -AssemblyName System.Drawing

$outDir = "app/src/main/res/drawable-xhdpi"
if (-not (Test-Path $outDir)) {
    New-Item -ItemType Directory -Path $outDir -Force | Out-Null
}
$outFile = Join-Path $outDir "banner.png"

$bmp = New-Object System.Drawing.Bitmap 320, 180
$g = [System.Drawing.Graphics]::FromImage($bmp)
$g.SmoothingMode = [System.Drawing.Drawing2D.SmoothingMode]::AntiAlias
$g.TextRenderingHint = [System.Drawing.Text.TextRenderingHint]::AntiAliasGridFit

$bgColor = [System.Drawing.Color]::FromArgb(11, 122, 59)
$g.Clear($bgColor)

$whiteBrush = New-Object System.Drawing.SolidBrush ([System.Drawing.Color]::White)
$darkBrush = New-Object System.Drawing.SolidBrush ([System.Drawing.Color]::FromArgb(26, 26, 26))

# Balon: elipse blanca (20, 50, 80, 80) + pentagono oscuro centrado en (60, 90) r=16
$g.FillEllipse($whiteBrush, 20, 50, 80, 80)

$cx = 60.0
$cy = 90.0
$r = 16.0
$points = New-Object 'System.Drawing.PointF[]' 5
for ($i = 0; $i -lt 5; $i++) {
    $angle = (-90.0 + $i * 72.0) * [Math]::PI / 180.0
    $points[$i] = New-Object System.Drawing.PointF ([float]($cx + $r * [Math]::Cos($angle)), [float]($cy + $r * [Math]::Sin($angle)))
}
$g.FillPolygon($darkBrush, $points)

$font = New-Object System.Drawing.Font ("Segoe UI", 28, [System.Drawing.FontStyle]::Bold, [System.Drawing.GraphicsUnit]::Pixel)
$g.DrawString("F$([char]0x00FA)tbol", $font, $whiteBrush, 112, 52)
$g.DrawString("en Casa", $font, $whiteBrush, 112, 92)

$bmp.Save($outFile, [System.Drawing.Imaging.ImageFormat]::Png)

$font.Dispose()
$whiteBrush.Dispose()
$darkBrush.Dispose()
$g.Dispose()
$bmp.Dispose()
