# Copier dans backend.tf après création du bucket S3 et de la table DynamoDB.
terraform {
  backend "s3" {
    bucket         = "REMPLACER-par-un-bucket-unique"
    key            = "location-voitures/terraform.tfstate"
    region         = "eu-west-1"
    encrypt        = true
    use_lockfile   = true
  }
}
