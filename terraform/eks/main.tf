data "aws_availability_zones" "available" { state = "available" }

module "vpc" {
  source = "terraform-aws-modules/vpc/aws"
  version = "5.21.0"
  name = "${var.project_name}-vpc"
  cidr = "10.0.0.0/16"
  azs = slice(data.aws_availability_zones.available.names, 0, 2)
  private_subnets = ["10.0.1.0/24", "10.0.2.0/24"]
  public_subnets = ["10.0.101.0/24", "10.0.102.0/24"]
  enable_nat_gateway = true
  single_nat_gateway = true
  enable_dns_hostnames = true
  public_subnet_tags = { "kubernetes.io/role/elb" = "1" }
  private_subnet_tags = { "kubernetes.io/role/internal-elb" = "1" }
}

module "eks" {
  source = "terraform-aws-modules/eks/aws"
  version = "21.31.0"
  name = "${var.project_name}-cluster"
  kubernetes_version = var.kubernetes_version
  endpoint_public_access = true
  endpoint_public_access_cidrs = var.admin_cidrs
  enable_cluster_creator_admin_permissions = true
  vpc_id = module.vpc.vpc_id
  subnet_ids = module.vpc.private_subnets
  authentication_mode = "API_AND_CONFIG_MAP"
  access_entries = var.github_actions_role_arn == "" ? {} : {
    github_actions = {
      principal_arn = var.github_actions_role_arn
      kubernetes_groups = ["location-deployer"]
    }
  }
  eks_managed_node_groups = {
    default = {
      name = "${var.project_name}-nodes"
      instance_types = [var.node_instance_type]
      min_size = 1
      max_size = 3
      desired_size = var.desired_nodes
      capacity_type = "ON_DEMAND"
    }
  }
  tags = { Project = var.project_name, ManagedBy = "Terraform" }
}
