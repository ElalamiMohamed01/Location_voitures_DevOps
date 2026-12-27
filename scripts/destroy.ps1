$ErrorActionPreference = 'Stop'
$TfDir = Join-Path (Resolve-Path (Join-Path $PSScriptRoot '..')).Path 'terraform/eks'
if (-not (Test-Path (Join-Path $TfDir 'terraform.tfvars'))) { throw 'terraform.tfvars introuvable.' }
Write-Warning 'Cette action supprime le cluster, les nœuds et les ressources AWS gérées par Terraform.'
$answer = Read-Host 'Tape DESTROY pour continuer'
if ($answer -cne 'DESTROY') { throw 'Destruction annulée.' }
terraform -chdir=$TfDir destroy
if ($LASTEXITCODE -ne 0) { throw 'terraform destroy a échoué' }
