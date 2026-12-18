$ErrorActionPreference = 'Stop'
$projectRoot = $PSScriptRoot
$tomcatHome = $env:CATALINA_HOME
if ([string]::IsNullOrWhiteSpace($tomcatHome) -or !(Test-Path (Join-Path $tomcatHome 'bin/catalina.bat'))) {
  throw "Install Tomcat 11, set CATALINA_HOME to its folder, and run this script again."
}
$javaCommand = Get-Command javac -ErrorAction Stop
$javaHome = Split-Path (Split-Path $javaCommand.Source -Parent) -Parent
$javaVersion = (& $javaCommand.Source -version 2>&1 | Select-Object -First 1).ToString()
if ($javaVersion -notmatch '17\.') { throw "JDK 17 is required. Found: $javaVersion" }
$env:JAVA_HOME = $javaHome
$env:JRE_HOME = $javaHome
$env:CATALINA_BASE = $tomcatHome
$env:VYAPARLUX_DB_URL = if ($env:VYAPARLUX_DB_URL) { $env:VYAPARLUX_DB_URL } else { 'jdbc:mysql://localhost:3306/vyaparlux_db?useSSL=false&serverTimezone=Asia/Kolkata&characterEncoding=UTF-8' }
$env:VYAPARLUX_DB_USER = if ($env:VYAPARLUX_DB_USER) { $env:VYAPARLUX_DB_USER } else { 'root' }
if ([string]::IsNullOrWhiteSpace($env:VYAPARLUX_DB_PASSWORD)) {
  $secure = Read-Host "MySQL password for $($env:VYAPARLUX_DB_USER)" -AsSecureString
  $pointer = [Runtime.InteropServices.Marshal]::SecureStringToBSTR($secure)
  try { $env:VYAPARLUX_DB_PASSWORD = [Runtime.InteropServices.Marshal]::PtrToStringBSTR($pointer) }
  finally { [Runtime.InteropServices.Marshal]::ZeroFreeBSTR($pointer) }
}
$servletJar = Join-Path $tomcatHome 'lib/servlet-api.jar'
if (!(Test-Path $servletJar)) { throw "Tomcat Servlet API was not found at $servletJar" }
$lib = Join-Path $projectRoot 'WebContent/WEB-INF/lib'
$jars = Get-ChildItem -LiteralPath $lib -Filter '*.jar' | ForEach-Object FullName
$classPath = (@($servletJar) + $jars) -join ';'
$classes = Join-Path $projectRoot 'WebContent/WEB-INF/classes'
New-Item -ItemType Directory -Force -Path $classes | Out-Null
$sources = Get-ChildItem -LiteralPath (Join-Path $projectRoot 'src/main/java') -Recurse -Filter '*.java' | ForEach-Object FullName
& $javaCommand.Source -encoding UTF-8 -cp $classPath -d $classes $sources
if ($LASTEXITCODE -ne 0) { throw 'Java compilation failed.' }
$deployment = Join-Path $tomcatHome 'webapps/VyaparLux'
New-Item -ItemType Directory -Force -Path $deployment | Out-Null
Copy-Item -Path (Join-Path $projectRoot 'WebContent/*') -Destination $deployment -Recurse -Force
Write-Host 'VyaparLux deployed. Open http://localhost:8080/VyaparLux/ after Tomcat starts.' -ForegroundColor Green
Write-Host 'Stop the server with Ctrl+C in this window.'
& (Join-Path $tomcatHome 'bin/catalina.bat') run
