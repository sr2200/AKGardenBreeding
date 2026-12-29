# AK Garden Breeding: thumbnail for the mod's download page (1280x720 PNG).
# The mod icon (pixel art) scaled up without smoothing, the title, a crossing panel (two parents -> children) and the main features.
# Uses the Japanese font BIZ UDGothic that comes with Windows. Run with PowerShell 7 (pwsh): Windows PowerShell 5 garbles the Japanese text.
# Usage (in Source/GardenBreeding): pwsh tools/thumbnail/genthumb.ps1 [output.png] [version]
param(
    [string]$Out = "../../Docs/release/thumbnail.png",
    [string]$Version = ""
)
$ErrorActionPreference = 'Stop'
Add-Type -AssemblyName System.Drawing
$root = Split-Path -Parent (Split-Path -Parent $PSScriptRoot)   # Source/GardenBreeding
if (-not $Version) {
    $m = [regex]::Match((Get-Content (Join-Path $root 'gradle.properties') -Raw), '(?m)^version=(\S+)')
    $Version = $m.Groups[1].Value
}
$W = 1280; $H = 720
$bmp = New-Object System.Drawing.Bitmap $W, $H
$g = [System.Drawing.Graphics]::FromImage($bmp)
$g.SmoothingMode = 'AntiAlias'
$g.TextRenderingHint = 'AntiAliasGridFit'
function Color([string]$hex, [int]$a = 255) {
    $c = [System.Drawing.ColorTranslator]::FromHtml($hex)
    return [System.Drawing.Color]::FromArgb($a, $c.R, $c.G, $c.B)
}
function Brush([string]$hex, [int]$a = 255) { New-Object System.Drawing.SolidBrush (Color $hex $a) }
$family = 'BIZ UDGothic'

# --- sky and ground (a garden bed: grass, then dark soil) ---
$sky = New-Object System.Drawing.Drawing2D.LinearGradientBrush (New-Object System.Drawing.Rectangle 0, 0, $W, 560), (Color '#7CC6F0'), (Color '#E4F6FF'), 90
$g.FillRectangle($sky, 0, 0, $W, 560)
$g.SmoothingMode = 'None'   # sharp block edges
$B = 40
for ($x = 0; $x -lt $W; $x += $B) {
    $g.FillRectangle((Brush '#6CC45A'), $x, 560, $B, 16)
    $g.FillRectangle((Brush '#4F9E40'), $x, 576, $B, 6)
    for ($y = 582; $y -lt $H; $y += $B) {
        $shade = if ((($x / $B) + (($y - 582) / $B)) % 2 -eq 0) { '#5A3A22' } else { '#4D311D' }
        $g.FillRectangle((Brush $shade), $x, $y, $B, $B)
    }
}
foreach ($c in @(@(140, 60, 5), @(600, 36, 4), @(1010, 80, 5))) {
    for ($i = 0; $i -lt $c[2]; $i++) { $g.FillRectangle((Brush '#F7FCFF'), $c[0] + $i * 30, $c[1], 30, 24) }
    for ($i = 1; $i -lt $c[2] - 1; $i++) { $g.FillRectangle((Brush '#F7FCFF'), $c[0] + $i * 30, $c[1] - 18, 30, 18) }
}

# A small pixel flower: 7x9 cells of $s px. $petal / $dark are the petal colours, $center the middle.
function Flower([int]$x, [int]$y, [int]$s, [string]$petal, [string]$dark, [string]$center) {
    $map = @(
        '..ppp..',
        '.pdpdp.',
        'ppdcdpp',
        '.pdpdp.',
        '..ppp..',
        '...g...',
        'll.g...',
        '.llg.ll',
        '...gll.'
    )
    for ($r = 0; $r -lt $map.Count; $r++) {
        for ($q = 0; $q -lt 7; $q++) {
            $ch = $map[$r][$q]
            $col = switch ($ch) { 'p' { $petal } 'd' { $dark } 'c' { $center } 'g' { '#3E8E35' } 'l' { '#5DBB4C' } default { $null } }
            if ($col) { $g.FillRectangle((Brush $col), $x + $q * $s, $y + $r * $s, $s, $s) }
        }
    }
}

# --- a few flowers growing on the ground line ---
$ground = @(
    @(36, '#E84A4A', '#B22E2E', '#FFD54A'), @(1150, '#F5D33B', '#C9A21A', '#FF8A3D'),
    @(1210, '#B57BEA', '#8A52C2', '#FFF3A0')
)
foreach ($f in $ground) { Flower $f[0] 506 6 $f[1] $f[2] $f[3] }

$g.SmoothingMode = 'AntiAlias'
# --- the mod icon, big and sharp ---
$icon = [System.Drawing.Image]::FromFile((Join-Path $root 'src/main/resources/assets/ak_garden/icon.png'))
$g.InterpolationMode = 'NearestNeighbor'
$g.PixelOffsetMode = 'Half'
$g.FillEllipse((Brush '#000000' 60), 80, 548, 430, 40)
$g.DrawImage($icon, 70, 120, 448, 448)
$g.PixelOffsetMode = 'Default'
$g.InterpolationMode = 'HighQualityBicubic'

function OutlinedText([string]$text, [float]$size, [string]$style, [float]$x, [float]$y, [string]$fill, [string]$outline, [float]$width) {
    $path = New-Object System.Drawing.Drawing2D.GraphicsPath
    $font = New-Object System.Drawing.FontFamily $family
    $path.AddString($text, $font, [int][System.Drawing.FontStyle]::$style, $size, (New-Object System.Drawing.PointF $x, $y), [System.Drawing.StringFormat]::GenericTypographic)
    $pen = New-Object System.Drawing.Pen (Color $outline), $width
    $pen.LineJoin = 'Round'
    $g.DrawPath($pen, $path)
    $g.FillPath((Brush $fill), $path)
}
OutlinedText 'AK Garden Breeding' 70 'Bold' 562 124 '#FFFFFF' '#2E1F14' 12
OutlinedText '花を掛け合わせて、まだ見ぬ花を咲かせる' 36 'Bold' 566 224 '#FFE0F0' '#2E1F14' 9

# --- crossing panel: red x yellow -> orange, red, yellow, a rare variegated child ---
$px0 = 566; $py0 = 296; $pw = 670; $ph = 160
$g.FillRectangle((Brush '#FBF4E4' 235), $px0, $py0, $pw, $ph)
$g.DrawRectangle((New-Object System.Drawing.Pen (Color '#6B4A2E'), 3), $px0, $py0, $pw, $ph)
$g.SmoothingMode = 'None'
$s = 10
$fy = $py0 + 54
Flower ($px0 + 20) $fy $s '#E84A4A' '#B22E2E' '#FFD54A'
Flower ($px0 + 146) $fy $s '#F5D33B' '#C9A21A' '#FF8A3D'
Flower ($px0 + 330) $fy $s '#FF9A3D' '#D06A1A' '#FFE48A'
Flower ($px0 + 410) $fy $s '#E84A4A' '#B22E2E' '#FFD54A'
Flower ($px0 + 490) $fy $s '#F5D33B' '#C9A21A' '#FF8A3D'
Flower ($px0 + 570) $fy $s '#8A3FD0' '#FFFFFF' '#FFD54A'   # the rare one: purple with white streaks
$g.SmoothingMode = 'AntiAlias'
$mark = New-Object System.Drawing.Font $family, 44, ([System.Drawing.FontStyle]::Bold), ([System.Drawing.GraphicsUnit]::Pixel)
$g.DrawString('×', $mark, (Brush '#6B4A2E'), $px0 + 92, $py0 + 66)
$arrow = New-Object System.Drawing.Pen (Color '#6B4A2E'), 8
$arrow.EndCap = 'ArrowAnchor'
$g.DrawLine($arrow, $px0 + 230, $py0 + 92, $px0 + 312, $py0 + 92)
$small = New-Object System.Drawing.Font $family, 20, ([System.Drawing.FontStyle]::Bold), ([System.Drawing.GraphicsUnit]::Pixel)
$g.DrawString('親', $small, (Brush '#6B4A2E'), $px0 + 106, $py0 + 16)
$g.DrawString('子（ときどき変わり咲き）', $small, (Brush '#6B4A2E'), $px0 + 350, $py0 + 16)
# sparkles around the rare child
foreach ($p in @(@(650, 56), @(658, 110), @(642, 146))) {
    $g.FillRectangle((Brush '#FFB300'), $px0 + $p[0] - 7, $py0 + $p[1] - 2, 14, 4)
    $g.FillRectangle((Brush '#FFB300'), $px0 + $p[0] - 2, $py0 + $p[1] - 7, 4, 14)
}

# --- feature chips ---
$chips = @('8系統・名前付き品種52種', '土地に合う花が育つ', '図鑑と品種登録', '7日ごとの品評会', '作物の品種改良')
$chipFont = New-Object System.Drawing.Font $family, 24, ([System.Drawing.FontStyle]::Bold), ([System.Drawing.GraphicsUnit]::Pixel)
$cx = 566; $cy = 478
foreach ($t in $chips) {
    $size = $g.MeasureString($t, $chipFont)
    $cw = [int]$size.Width + 24
    if ($cx + $cw -gt $W - 30) { $cx = 566; $cy += 48 }
    $g.FillRectangle((Brush '#2E1F14' 220), $cx, $cy, $cw, 40)
    $g.DrawRectangle((New-Object System.Drawing.Pen (Color '#F48FB1'), 2), $cx, $cy, $cw, 40)
    $g.DrawString($t, $chipFont, (Brush '#FFFFFF'), $cx + 12, $cy + 7)
    $cx += $cw + 12
}

# --- footer: version / environment ---
$foot = New-Object System.Drawing.Font $family, 26, ([System.Drawing.FontStyle]::Bold), ([System.Drawing.GraphicsUnit]::Pixel)
$text = "Minecraft Java Edition 26.4.1  /  Fabric      v$Version"
$fw = $g.MeasureString($text, $foot).Width
$g.FillRectangle((Brush '#000000' 140), 0, $H - 56, $W, 56)
$g.DrawString($text, $foot, (Brush '#FFFFFF'), $W - $fw - 30, $H - 44)

$outPath = if ([System.IO.Path]::IsPathRooted($Out)) { $Out } else { Join-Path $root $Out }
$bmp.Save($outPath, [System.Drawing.Imaging.ImageFormat]::Png)
$g.Dispose(); $bmp.Dispose(); $icon.Dispose()
Write-Host "thumbnail -> $outPath (v$Version)"
