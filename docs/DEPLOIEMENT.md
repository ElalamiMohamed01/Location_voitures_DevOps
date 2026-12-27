# Guide de déploiement

## 1. Outils et paramètres

Installer/configurer Java 17, Maven, Docker, Git, `kubectl`, Terraform 1.6+, Ansible avec collection `kubernetes.core`, AWS CLI v2 et Helm. Pour AWS : vérifier le compte, la région et le budget. Le cluster EKS, deux nœuds, le stockage et le NAT peuvent coûter de l'argent. Terraform n'est pas installé sur le poste de départ de ce projet.

Créer un dépôt GitHub personnel, pousser le code, puis protéger `main` et `develop`. Remplacer `REMPLACER` par le nom minuscule du propriétaire GitHub dans les trois overlays Kustomize. Régler le tag GHCR comme public pour autoriser le pull sans secret, ou configurer un `imagePullSecret` dans chaque namespace si le package reste privé.

## 2. Créer le cluster avec Terraform

Après avoir créé et édité `terraform/eks/terraform.tfvars`, la commande `./scripts/provision.ps1 -TargetEnvironment staging` enchaîne l'application Terraform, la configuration de `kubectl`, la création des secrets PostgreSQL depuis `DB_USER`/`DB_PASSWORD`, puis Ansible. Elle utilise les outils dans le PATH PowerShell et AWS CLI avec une identité déjà connectée. Les prérequis externes (compte AWS, CIDR, dépôt GHCR, DNS/TLS, variables GitHub) doivent être préparés une fois.

```powershell
cd terraform/eks
Copy-Item terraform.tfvars.example terraform.tfvars
# Éditer admin_cidrs : mettre l'IPv4 publique personnelle au format /32.
terraform init
terraform fmt -check
terraform validate
terraform plan -out tfplan
# Relire le plan et vérifier les frais avant l'étape suivante.
terraform apply tfplan
aws eks update-kubeconfig --region eu-west-1 --name emsi-location-cluster
kubectl get nodes
```

Avant l'utilisation réelle, créer un bucket S3 unique, chiffré et versionné, copier `backend.example.tf` vers `backend.tf`, remplacer le nom du bucket, puis `terraform init -migrate-state`. Ne jamais committer `backend.tf` ni le state. Le backend S3 utilise le verrouillage natif `use_lockfile`. Une initialisation sans ce backend est réservée à une première démonstration ; le dépôt ignore les fichiers d'état.

## 3. Ajouter le rôle GitHub OIDC

Créer un provider OIDC GitHub dans IAM et un rôle de déploiement dont la confiance est limitée au dépôt GitHub personnel (et aux branches autorisées). Le rôle a besoin de `eks:DescribeCluster` pour obtenir le kubeconfig. Dans `terraform.tfvars`, renseigner son ARN dans `github_actions_role_arn`, puis relancer `terraform apply` pour l'ajouter à EKS avec le groupe Kubernetes `location-deployer`.

Dans les réglages GitHub > Secrets and variables > Actions, ajouter : secret `AWS_ROLE_ARN` ; variables `AWS_REGION` (ex. `eu-west-1`) et `EKS_CLUSTER_NAME` (ex. `emsi-location-cluster`). Le rôle OIDC est une dépendance à créer dans IAM ; aucun secret AWS à longue durée ne doit être committé.

## 4. Installer Ingress, monitoring et logs

Installer NGINX, Metrics Server, Prometheus/Grafana/Alertmanager, Loki et Fluent Bit. Le playbook Ansible épingle leurs charts aux versions 4.15.1, 3.14.0, 96.9.5, 21.6.5 et 0.59.0 respectivement. Exemple de commandes Helm manuelles :

```powershell
helm repo add ingress-nginx https://kubernetes.github.io/ingress-nginx
helm repo add prometheus-community https://prometheus-community.github.io/helm-charts
helm repo add grafana-community https://grafana-community.github.io/helm-charts
helm repo add fluent https://fluent.github.io/helm-charts
helm repo add metrics-server https://kubernetes-sigs.github.io/metrics-server/
helm repo update
helm upgrade --install ingress-nginx ingress-nginx/ingress-nginx --version 4.15.1 --namespace ingress-nginx --create-namespace
helm upgrade --install metrics-server metrics-server/metrics-server --version 3.14.0 --namespace kube-system
helm upgrade --install monitoring prometheus-community/kube-prometheus-stack --version 96.9.5 --namespace monitoring --create-namespace --set prometheus.prometheusSpec.serviceMonitorSelectorNilUsesHelmValues=false --set prometheus.prometheusSpec.serviceMonitorNamespaceSelector="{}" --set prometheus.prometheusSpec.ruleSelectorNilUsesHelmValues=false
helm upgrade --install loki grafana-community/loki --version 21.6.5 --namespace monitoring --set deploymentMode=Monolithic --set loki.auth_enabled=false --set singleBinary.replicas=1
```

Configurer Fluent Bit pour expédier les logs de tous les pods vers `http://loki.monitoring.svc.cluster.local:3100/loki/api/v1/push`. Conserver ce réglage dans les valeurs Helm de Fluent Bit (pas de secret requis pour cet endpoint interne) et vérifier l'arrivée d'un log dans Grafana Explore. La taille/stockage Loki ci-dessus convient à une démonstration, pas à une rétention de production.

Configurer DNS des trois hôtes d'Ingress et le TLS : installer cert-manager ou créer le secret TLS `location-tls` dans chaque namespace avec le certificat du domaine. Changer les hôtes `*.example.com` dans les overlays avant exposition publique.

Pour e-mail, configurer un receiver Alertmanager avec serveur SMTP et identifiants fournis par Secret Kubernetes dans le namespace `monitoring`. Ne pas inscrire le mot de passe SMTP en clair dans Git. Tester trois alertes au minimum et garder la preuve de notification.

## 5. Préparer les namespaces et secrets

Connecter `kubectl` en administrateur puis appliquer chaque overlay une première fois pour créer les namespaces et objets :

```powershell
kubectl apply -k kubernetes/overlays/development
kubectl apply -k kubernetes/overlays/staging
kubectl apply -k kubernetes/overlays/production
```

Dans chaque namespace, créer les identifiants PostgreSQL à partir de variables locales (remplacer les valeurs dans ton terminal, ne pas les écrire dans un fichier versionné) :

```powershell
$env:DB_USER = Read-Host 'Utilisateur PostgreSQL'
$secure = Read-Host 'Mot de passe PostgreSQL' -AsSecureString
$plain = [System.Net.NetworkCredential]::new('', $secure).Password
foreach ($ns in 'development','staging','production') {
  kubectl -n $ns create secret generic location-db-auth --from-literal="username=$env:DB_USER" --from-literal="password=$plain"
}
Remove-Variable plain,secure -ErrorAction SilentlyContinue
```

Créer aussi le secret `location-tls` dans chaque namespace, ou adapter l'Ingress à cert-manager. Vérifier l'accès GHCR des pods si le package est privé.

## 6. Déployer et vérifier

`develop` déclenche l'image et le déploiement recette après réussite du job `verify`. L'environnement GitHub `recette` doit avoir les secrets/variables AWS. Pour la première installation, le déploiement initial des namespaces/services peut être fait par l'administrateur avec Ansible :

```powershell
ansible-galaxy collection install -r ansible/requirements.yml
ansible-playbook ansible/playbook.yml -e target_environment=staging
```

À la première exécution, créer un package GHCR publiquement accessible ou ajouter les `imagePullSecrets` nécessaires. Pour la production, aller dans Actions > Production deployment, fournir un SHA d'image existant et lancer le workflow. GitHub attend l'approbation manuelle configurée sur l'environnement `production`.

```powershell
kubectl -n staging get pods,svc,ingress
kubectl -n staging rollout status deploy/location-api
kubectl -n staging port-forward svc/location-api 8080:8080
```

Dans un autre terminal, tester `http://localhost:8080/actuator/health`, puis créer une voiture et une réservation avec `Invoke-RestMethod` ou curl. Vérifier les métriques dans Prometheus et Grafana, puis les logs dans Loki.

## 7. Rollback et destruction

```powershell
kubectl -n production rollout history deployment/location-api
kubectl -n production rollout undo deployment/location-api
kubectl -n production rollout status deployment/location-api
```

Le rollback Kubernetes revient à l'image précédente du Deployment. Les migrations Flyway sont conçues ici comme migrations additives ; une migration destructive nécessite un plan de compatibilité avant retour de version.

Pour arrêter et supprimer l'infrastructure AWS gérée par Terraform : `terraform destroy` dans `terraform/eks`. Lire le plan de destruction et sauvegarder les données utiles avant confirmation. Supprimer séparément le bucket d'état uniquement si l'état n'est plus requis.
