$ErrorActionPreference = 'Stop'
Set-Location $PSScriptRoot
mvn -q compile dependency:build-classpath "-Dmdep.outputFile=target/cp"
if ($LASTEXITCODE) {throw 'Maven dependency resolution failed'}
java "-Dfile.encoding=UTF-8" -cp ("target/classes;" + (Get-Content target/cp -Raw).Trim()) tools/LocalUser.java
if ($LASTEXITCODE) {throw 'Local session creation failed'}
