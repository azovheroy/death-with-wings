param([Parameter(Mandatory=$true)][string]$Path)
$lines = [System.IO.File]::ReadAllLines($Path)
$lines[1] = '  "subtitles.deathwithwings.missile_flight": "\u5bfc\u5f39\uff1a\u98de\u884c",'
$lines[2] = '  "subtitles.deathwithwings.artillery_flight": "\u70ae\u5f39\uff1a\u98de\u884c",'
$lines[3] = '  "subtitles.deathwithwings.rocket_flight": "\u706b\u7bad\u5f39\uff1a\u98de\u884c",'
[System.IO.File]::WriteAllLines($Path, $lines, [System.Text.UTF8Encoding]::new($false))
