variable "aws_region" {
  type = string
  default = "eu-west-1"
  description = "Région AWS"
}
variable "project_name" {
  type = string
  default = "emsi-location"
}
variable "kubernetes_version" {
  type = string
  default = "1.34"
}
variable "node_instance_type" {
  type = string
  default = "t3.medium"
}
variable "desired_nodes" {
  type = number
  default = 2
}
variable "admin_cidrs" {
  type = list(string)
  description = "CIDR publics autorisés à joindre le point d'accès EKS (ex: adresse IPv4 personnelle /32)."
}
variable "github_actions_role_arn" {
  type = string
  default = ""
  description = "ARN du rôle IAM assumé par GitHub Actions via OIDC."
}
