# Builds SoloLevelling.apk with the Android SDK already on this PC. No Gradle, no downloads.
# Run:  powershell -ExecutionPolicy Bypass -File build.ps1
$ErrorActionPreference = 'Stop'
Set-Location $PSScriptRoot
$sdk = "$env:LOCALAPPDATA\Android\sdk"
$bt  = "$sdk\build-tools\35.0.0"
$jar = "$sdk\platforms\android-35\android.jar"
$env:JAVA_HOME = 'C:\Program Files\Android\Android Studio\jbr'
$env:Path = "$env:JAVA_HOME\bin;$env:Path"
function Check($what) { if ($LASTEXITCODE -ne 0) { throw "$what failed" } }
$o = Join-Path $env:TEMP ("earlyrise-" + [guid]::NewGuid().ToString('N'))
New-Item -ItemType Directory "$o\gen","$o\cls","$o\dex" | Out-Null

& "$bt\aapt2.exe" compile --dir res -o "$o\res.zip"; Check 'aapt2 compile'
& "$bt\aapt2.exe" link -I $jar --manifest AndroidManifest.xml -A assets --java "$o\gen" -o "$o\app.apk" "$o\res.zip"; Check 'aapt2 link'
$src = @(Get-ChildItem src,"$o\gen" -Recurse -Filter *.java | ForEach-Object FullName)
& javac -nowarn -encoding UTF-8 -source 11 -target 11 -classpath $jar -d "$o\cls" $src; Check 'javac'
$cls = @(Get-ChildItem "$o\cls" -Recurse -Filter *.class | ForEach-Object FullName)
& java -cp "$bt\lib\d8.jar" com.android.tools.r8.D8 --release --lib $jar --min-api 26 --output "$o\dex" $cls; Check 'd8'
& jar uf "$o\app.apk" -C "$o\dex" classes.dex; Check 'jar'
& "$bt\zipalign.exe" -f 4 "$o\app.apk" "$o\aligned.apk"; Check 'zipalign'

# Keep the signing folder: updates only install over the old app when signed with the same key.
if (-not (Test-Path signing\earlyrise.jks)) {
  New-Item -ItemType Directory -Force signing | Out-Null
  $pw = [guid]::NewGuid().ToString('N')
  Set-Content signing\password.txt $pw -NoNewline -Encoding ascii
  & keytool -genkeypair -keystore signing\earlyrise.jks -storepass $pw -keypass $pw -alias earlyrise -keyalg RSA -keysize 2048 -validity 10000 -dname 'CN=Early Rise'; Check 'keytool'
}
& java -jar "$bt\lib\apksigner.jar" sign --ks signing\earlyrise.jks --ks-pass file:signing\password.txt --out SoloLevelling.apk "$o\aligned.apk"; Check 'apksigner'
& java -jar "$bt\lib\apksigner.jar" verify --verbose SoloLevelling.apk; Check 'verify'
& "$bt\aapt2.exe" dump badging SoloLevelling.apk
Get-Item SoloLevelling.apk | Select-Object FullName, Length
