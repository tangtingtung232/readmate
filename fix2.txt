$ErrorActionPreference = 'Continue'
$proj = 'D:\dicoding\ReadMate'
$log = "$proj\fix2.log"
function Log($m) { $m | Tee-Object -FilePath $log -Append }
Set-Content $log 'fix2 start'
Set-Location $proj
foreach ($f in @('README.md','README.en.md')) {
  $lines = Get-Content $f
  $out = @(); $skip = $false
  foreach ($l in $lines) {
    if ($l -match '^<<<<<<<') { $skip = $true; continue }
    if ($l -match '^=======') { $skip = $false; continue }
    if ($l -match '^>>>>>>>') { continue }
    if (-not $skip) { $out += $l }
  }
  Set-Content $f $out -Encoding UTF8
}
Remove-Item fix1.ps1, fix1.txt, release-v13-fix.log -ErrorAction SilentlyContinue
git add -A
Log '--- staged ---'
$staged = git diff --cached --name-only
$staged | ForEach-Object { Log $_ }
if ($staged -match 'keystore\.properties$|\.jks$|\.keystore$|fix|release-v13') { Log 'ERROR bad staged'; exit 1 }
Log 'staged clean'
git commit -m 'ReadMate v1.3: file size fix, update link, signed release setup' 2>&1 | ForEach-Object { Log $_ }
git push origin main 2>&1 | ForEach-Object { Log $_ }
Log "push exit=$LASTEXITCODE"
git stash drop 2>&1 | ForEach-Object { Log $_ }
Log '--- status ---'
git status --porcelain 2>&1 | ForEach-Object { Log $_ }
git log --oneline -3 2>&1 | ForEach-Object { Log $_ }
Log 'DONE-FIX2'
