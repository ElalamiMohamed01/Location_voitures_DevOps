param(
  [ValidateSet('development','staging','production')]
  [string]$TargetEnvironment = 'staging'
)
$ErrorActionPreference = 'Stop'
$ProjectRoot = (Resolve-Path (Join-Path $PSScriptRoot '..')).Path
foreach ($tool in @('terraform','aws','kubectl','ansible-galaxy','ansible-playbook')) {
  if (-not (Get-Command $tool -ErrorAction SilentlyContinue)) { throw "Outil manquant : $tool" }
}
if (-not $env:DB_USER -or -not $env:DB_PASSWORD) { throw 'Définis DB_USER et DB_PASSWORD avant le lancement. Ces valeurs ne sont pas enregistrées dans Git.' }
$TfDir = Join-Path $ProjectRoot 'terraform/eks'
if (-not (Test-Path (Join-Path $TfDir 'terraform.tfvars'))) { throw 'Copie terraform.tfvars.example en terraform.tfvars et remplace le CIDR admin avant provisionnement.' }
terraform -chdir=$TfDir fmt -check
if ($LASTEXITCODE -ne 0) { throw 'terraform fmt -check a échoué' }
terraform -chdir=$TfDir init
if ($LASTEXITCODE -ne 0) { throw 'terraform init a échoué' }
terraform -chdir=$TfDir validate
if ($LASTEXITCODE -ne 0) { throw 'terraform validate a échoué' }
terraform -chdir=$TfDir apply -auto-approve
if ($LASTEXITCODE -ne 0) { throw 'terraform apply a échoué' }
$Region = (Select-String -Path (Join-Path $TfDir 'terraform.tfvars') -Pattern '^aws_region\s*=\s*"([^"]+)"').Matches.Groups[1].Value
$Cluster = (terraform -chdir=$TfDir output -raw cluster_name)
if (-not $Region -or -not $Cluster) { throw 'Région ou nom de cluster manquant dans Terraform.' }
aws eks update-kubeconfig --region $Region --name $Cluster
if ($LASTEXITCODE -ne 0) { throw 'Mise à jour kubeconfig échouée' }
ansible-galaxy collection install -r (Join-Path $ProjectRoot 'ansible/requirements.yml')
if ($LASTEXITCODE -ne 0) { throw 'Installation de la collection Ansible échouée' }
foreach ($ns in @('development','staging','production')) {
  kubectl create namespace $ns --dry-run=client -o yaml | kubectl apply -f -
  if ($LASTEXITCODE -ne 0) { throw "Création du namespace $ns échouée" }
  kubectl -n $ns create secret generic location-db-auth --from-literal="username=$env:DB_USER" --from-literal="password=$env:DB_PASSWORD" --dry-run=client -o yaml | kubectl apply -f -
  if ($LASTEXITCODE -ne 0) { throw "Création du secret PostgreSQL dans $ns échouée" }
}
ansible-playbook (Join-Path $ProjectRoot 'ansible/playbook.yml') -e "target_environment=$TargetEnvironment"
if ($LASTEXITCODE -ne 0) { throw 'Déploiement Ansible échoué' }
Write-Host "Infrastructure et overlay $TargetEnvironment appliqués. Configure les DNS/TLS avant l'accès externe."
