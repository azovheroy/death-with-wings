param(
    [Parameter(Mandatory=$true)][string]$ProjectRoot,
    [Parameter(Mandatory=$true)][string]$SourceTexture
)

Add-Type -AssemblyName System.Drawing

$armorTextureDir = Join-Path $ProjectRoot 'src/main/resources/assets/deathwithwings/textures/models/armor'
$itemTextureDir = Join-Path $ProjectRoot 'src/main/resources/assets/deathwithwings/textures/item'
$itemModelDir = Join-Path $ProjectRoot 'src/main/resources/assets/deathwithwings/models/item'
$sourceModelDir = Join-Path $ProjectRoot 'src/main/resources/assets/deathwithwings/source_models'
New-Item -ItemType Directory -Force $armorTextureDir,$itemTextureDir,$itemModelDir,$sourceModelDir | Out-Null

Copy-Item -LiteralPath $SourceTexture -Destination (Join-Path $armorTextureDir 'remote_control_helmet_gradient_texture.png') -Force

$sourceBbmodel = 'C:\Users\Tryzub\Documents\Codex\2026-07-31\wo\outputs\Remote-Control-Helmet-Gradient-Wearable.bbmodel'
if (Test-Path -LiteralPath $sourceBbmodel) {
    $bbmodel = Get-Content -LiteralPath $sourceBbmodel -Raw | ConvertFrom-Json
    $bytes = [System.IO.File]::ReadAllBytes($SourceTexture)
    $bbmodel.textures[0].source = 'data:image/png;base64,' + [Convert]::ToBase64String($bytes)
    $bbmodel.textures[0].relative_path = 'textures/models/armor/remote_control_helmet_gradient_texture.png'
    $bbmodel.textures[0].namespace = 'deathwithwings'
    $bbmodel | ConvertTo-Json -Depth 100 -Compress | Set-Content -LiteralPath (Join-Path $sourceModelDir 'remote_control_helmet_gradient.bbmodel') -Encoding utf8
}

function Draw-Goggles([System.Drawing.Graphics]$g, [int]$ox, [int]$oy, [double]$scale) {
    $metal = [System.Drawing.Color]::FromArgb(255,50,55,57)
    $metalHi = [System.Drawing.Color]::FromArgb(255,104,110,108)
    $lens1 = [System.Drawing.Color]::FromArgb(255,26,104,146)
    $lens2 = [System.Drawing.Color]::FromArgb(255,83,207,237)
    $outline = [System.Drawing.Color]::FromArgb(255,16,19,20)
    $pOutline = New-Object System.Drawing.Pen($outline,[float](1.4*$scale))
    $pMetal = New-Object System.Drawing.Pen($metalHi,[float](1.1*$scale))
    $bMetal = New-Object System.Drawing.SolidBrush($metal)
    $bLens = New-Object System.Drawing.Drawing2D.LinearGradientBrush(
        (New-Object System.Drawing.Point($ox,$oy)),
        (New-Object System.Drawing.Point($ox,[int]($oy+12*$scale))), $lens2,$lens1)
    $left = New-Object System.Drawing.RectangleF([float]($ox-14*$scale),[float]($oy-7*$scale),[float](12*$scale),[float](10*$scale))
    $right = New-Object System.Drawing.RectangleF([float]($ox+2*$scale),[float]($oy-7*$scale),[float](12*$scale),[float](10*$scale))
    $g.FillRectangle($bMetal,$left); $g.FillRectangle($bMetal,$right)
    $g.DrawRectangle($pOutline,$left.X,$left.Y,$left.Width,$left.Height)
    $g.DrawRectangle($pOutline,$right.X,$right.Y,$right.Width,$right.Height)
    $li = New-Object System.Drawing.RectangleF([float]($left.X+2*$scale),[float]($left.Y+2*$scale),[float]($left.Width-4*$scale),[float]($left.Height-4*$scale))
    $ri = New-Object System.Drawing.RectangleF([float]($right.X+2*$scale),[float]($right.Y+2*$scale),[float]($right.Width-4*$scale),[float]($right.Height-4*$scale))
    $g.FillRectangle($bLens,$li); $g.FillRectangle($bLens,$ri)
    $g.DrawLine($pMetal,[float]($ox-2*$scale),[float]($oy-2*$scale),[float]($ox+2*$scale),[float]($oy-2*$scale))
    $g.DrawLine($pOutline,[float]($ox-14*$scale),[float]($oy+5*$scale),[float]($ox+14*$scale),[float]($oy+5*$scale))
    $pOutline.Dispose(); $pMetal.Dispose(); $bMetal.Dispose(); $bLens.Dispose()
}

function Write-Icon([string]$name, [System.Drawing.Color]$helmetColor, [bool]$drawHelmet) {
    $bmp = [System.Drawing.Bitmap]::new(32,32,[System.Drawing.Imaging.PixelFormat]::Format32bppArgb)
    $g = [System.Drawing.Graphics]::FromImage($bmp)
    $g.SmoothingMode = [System.Drawing.Drawing2D.SmoothingMode]::None
    $g.InterpolationMode = [System.Drawing.Drawing2D.InterpolationMode]::NearestNeighbor
    $g.Clear([System.Drawing.Color]::Transparent)
    if ($drawHelmet) {
        $dark = [System.Drawing.Color]::FromArgb(255,[Math]::Max(0,$helmetColor.R-45),[Math]::Max(0,$helmetColor.G-45),[Math]::Max(0,$helmetColor.B-45))
        $brush = New-Object System.Drawing.SolidBrush($helmetColor)
        $shadow = New-Object System.Drawing.SolidBrush($dark)
        $g.FillRectangle($shadow,7,7,18,17)
        $g.FillRectangle($brush,9,5,14,16)
        $g.FillRectangle($brush,7,9,4,12)
        $g.FillRectangle($brush,21,9,4,12)
        $g.FillRectangle($shadow,9,20,5,5)
        $g.FillRectangle($shadow,18,20,5,5)
        $brush.Dispose(); $shadow.Dispose()
    }
    Draw-Goggles $g 16 17 ($(if ($drawHelmet) {0.72} else {0.9}))
    $g.Dispose()
    $bmp.Save((Join-Path $itemTextureDir ($name + '.png')),[System.Drawing.Imaging.ImageFormat]::Png)
    $bmp.Dispose()
    $model = "{`n  `"parent`": `"minecraft:item/generated`",`n  `"textures`": {`n    `"layer0`": `"deathwithwings:item/$name`"`n  }`n}`n"
    [System.IO.File]::WriteAllText((Join-Path $itemModelDir ($name + '.json')),$model,[System.Text.UTF8Encoding]::new($false))
}

Write-Icon 'remote_control_visor' ([System.Drawing.Color]::Gray) $false
Write-Icon 'leather_remote_control_helmet' ([System.Drawing.Color]::FromArgb(167,105,68)) $true
Write-Icon 'chainmail_remote_control_helmet' ([System.Drawing.Color]::FromArgb(173,180,184)) $true
Write-Icon 'iron_remote_control_helmet' ([System.Drawing.Color]::FromArgb(219,219,211)) $true
Write-Icon 'golden_remote_control_helmet' ([System.Drawing.Color]::FromArgb(245,193,39)) $true
Write-Icon 'diamond_remote_control_helmet' ([System.Drawing.Color]::FromArgb(76,214,204)) $true
Write-Icon 'netherite_remote_control_helmet' ([System.Drawing.Color]::FromArgb(74,63,68)) $true
Write-Icon 'turtle_remote_control_helmet' ([System.Drawing.Color]::FromArgb(58,151,88)) $true
