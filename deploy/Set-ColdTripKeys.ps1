param([string]$Source = 'C:\SSAFY\workspace\1stprj\ColdTrip\.env')
$ErrorActionPreference = 'Stop'
$allowed = @('OPENROUTER_API_KEY', 'GOOGLE_CLIENT_ID', 'GOOGLE_CLIENT_SECRET',
    'KAKAO_CLIENT_ID', 'KAKAO_CLIENT_SECRET', 'NAVER_CLIENT_ID', 'NAVER_CLIENT_SECRET',
    'GEOAPIFY_API_KEY', 'TOUR_API_KEY', 'GOOGLE_PLACES_API_KEY')
$keys = @{}
foreach ($line in Get-Content -LiteralPath $Source -Encoding UTF8) {
    if ($line -cmatch '^([A-Z0-9_]+)=(.*)$' -and $allowed -ccontains $Matches[1]) {
        $value = $Matches[2].Trim().Trim('"').Trim("'")
        if (!$value) { continue }
        if ($value -match '[^!-~]|[\x27\x22$]') { throw "Invalid value for $($line.Split('=')[0])" }
        $keys[$line.Split('=')[0]] = $value
    }
}
if ($keys.OPENROUTER_API_KEY -notmatch '^sk-or-\S+$') { throw 'Set OPENROUTER_API_KEY first.' }
Write-Host 'Keys to replace on 100.92.240.60:' ($keys.Keys -join ', ')
if ($keys.Count -ne $allowed.Count) { throw 'Expected all ten keys. No changes made.' }
if ((Read-Host 'Type YES to upload and restart ColdTrip backend').Trim() -ine 'YES') {
    Write-Host 'Cancelled. No changes made.'
    return
}
$remote = @'
set -eu
cd ~/coldtrip-prod
umask 077
tr -d '\r' > keys.tmp
grep -q '^OPENROUTER_API_KEY=sk-or-' keys.tmp
test $(wc -l < keys.tmp) -eq 10
grep -E '^(MYSQL_DATABASE|MYSQL_USER|MYSQL_PASSWORD|JWT_SECRET)=' app.env > app.tmp
cat keys.tmp >> app.tmp
mv app.tmp app.env
: > keys.tmp
chmod 600 app.env
touch .env
sed -i '/^COLDTRIP_PROFILES=/d' .env
echo COLDTRIP_PROFILES=ai-live,portfolio >> .env
docker compose up -d --no-deps --force-recreate backend
'@
$keys.GetEnumerator() | ForEach-Object { "$($_.Key)=$($_.Value)" } |
    ssh.exe -o StrictHostKeyChecking=yes -i "$HOME\.ssh\yagubogu_ssh_key" yagubogu@100.92.240.60 ($remote.Replace("`r",""))
if ($LASTEXITCODE -ne 0) { throw 'Check SSH and ColdTrip backend status.' }
