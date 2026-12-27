# Démonstration finale

Durée indicative : 8 à 12 minutes.

1. Présenter l'application, les entités voiture/réservation et les routes principales.
2. Montrer l'historique Git personnel, les branches protégées et une pull request.
3. Faire une pull request de test et montrer le pipeline : tests, couverture, Gitleaks, scan Trivy et statut du build.
4. Montrer l'image taguée par SHA dans GHCR.
5. Montrer Terraform (plan, ressources VPC/EKS) et expliquer la recréation/commande de destruction. Ne pas lancer `apply` pendant la présentation sans vérifier le budget.
6. Montrer les namespaces développement, recette et production, les sondes, HPA, secrets Kubernetes, RBAC et politiques réseau.
7. Faire une réservation valide, puis une réservation qui chevauche la première et montrer le rejet.
8. Montrer les tableaux de bord Prometheus/Grafana, les logs Loki et tester les alertes de disponibilité, erreurs et latence. Conserver une capture ou un export comme preuve.
9. Déployer une version en recette, puis une version en production après validation manuelle ; montrer `kubectl rollout history` et un rollback.
10. Terminer par les limites connues et les améliorations possibles : sauvegarde PostgreSQL, TLS cert-manager, authentification des clients et test de charge.

Captures à joindre au rapport : pipeline vert et rapport JaCoCo, scan sécurité, ressource GHCR, `terraform plan`, pods/services/ingress, dashboards et alerte reçue, historique de rollout avant/après rollback.
