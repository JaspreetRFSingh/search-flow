terraform {
  required_version = ">= 1.6.0"

  required_providers {
    aws = {
      source  = "hashicorp/aws"
      version = "~> 5.0"
    }
    kubernetes = {
      source  = "hashicorp/kubernetes"
      version = "~> 2.0"
    }
    helm = {
      source  = "hashicorp/helm"
      version = "~> 2.0"
    }
  }

  backend "s3" {
    bucket         = "searchflow-terraform-state"
    key            = "infrastructure/terraform.tfstate"
    region         = "us-east-1"
    encrypt        = true
    dynamodb_table = "searchflow-terraform-locks"
  }
}

provider "aws" {
  region = var.aws_region

  default_tags {
    tags = {
      Project     = "searchflow"
      Environment = var.environment
      ManagedBy   = "terraform"
    }
  }
}

provider "kubernetes" {
  host                   = module.kubernetes.cluster_endpoint
  cluster_ca_certificate = base64decode(module.kubernetes.cluster_ca_certificate)
  exec {
    api_version = "client.authentication.k8s.io/v1beta1"
    command     = "aws"
    args = [
      "eks",
      "get-token",
      "--cluster-name",
      module.kubernetes.cluster_name
    ]
  }
}

provider "helm" {
  kubernetes {
    host                   = module.kubernetes.cluster_endpoint
    cluster_ca_certificate = base64decode(module.kubernetes.cluster_ca_certificate)
    exec {
      api_version = "client.authentication.k8s.io/v1beta1"
      command     = "aws"
      args = [
        "eks",
        "get-token",
        "--cluster-name",
        module.kubernetes.cluster_name
      ]
    }
  }
}

# VPC
module "vpc" {
  source = "terraform-aws-modules/vpc/aws"

  name = "searchflow-vpc"
  cidr = var.vpc_cidr

  azs             = var.availability_zones
  private_subnets = var.private_subnet_cidrs
  public_subnets  = var.public_subnet_cidrs

  enable_nat_gateway   = true
  single_nat_gateway   = var.environment == "development"
  enable_dns_hostnames = true
  enable_dns_support   = true

  tags = {
    Name = "searchflow-vpc"
  }
}

# EKS Cluster
module "kubernetes" {
  source = "./modules/kubernetes"

  cluster_name    = "searchflow-${var.environment}"
  cluster_version = "1.28"
  vpc_id          = module.vpc.vpc_id
  subnet_ids      = module.vpc.private_subnets

  node_groups = {
    general = {
      desired_capacity = var.environment == "production" ? 3 : 1
      max_capacity     = var.environment == "production" ? 6 : 2
      min_capacity     = var.environment == "production" ? 2 : 1
      instance_types   = var.environment == "production" ? ["m6i.xlarge"] : ["t3.medium"]
    }
  }

  tags = {
    Environment = var.environment
  }
}

# MSK (Kafka)
module "kafka" {
  source = "./modules/kafka"

  cluster_name       = "searchflow-kafka-${var.environment}"
  vpc_id             = module.vpc.vpc_id
  subnet_ids         = module.vpc.private_subnets
  kafka_version      = "3.5.1"
  number_of_broker_nodes = var.environment == "production" ? 3 : 1
  broker_instance_type = var.environment == "production" ? "kafka.m5.large" : "kafka.t3.small"

  tags = {
    Environment = var.environment
  }
}

# Elasticsearch
module "elasticsearch" {
  source = "./modules/elasticsearch"

  domain_name       = "searchflow-es-${var.environment}"
  vpc_id            = module.vpc.vpc_id
  subnet_ids        = module.vpc.private_subnets
  elasticsearch_version = "8.11"
  instance_type     = var.environment == "production" ? "r6g.large.search" : "t3.small.search"
  instance_count    = var.environment == "production" ? 3 : 1

  tags = {
    Environment = var.environment
  }
}

# PostgreSQL
module "postgres" {
  source = "./modules/postgres"

  identifier        = "searchflow-pg-${var.environment}"
  vpc_id            = module.vpc.vpc_id
  subnet_ids        = module.vpc.private_subnets
  engine_version    = "16.1"
  instance_class    = var.environment == "production" ? "db.r6g.large" : "db.t3.medium"
  allocated_storage = var.environment == "production" ? 200 : 50
  multi_az          = var.environment == "production"

  tags = {
    Environment = var.environment
  }
}

# ElastiCache (Redis)
module "redis" {
  source = "./modules/redis"

  cluster_id        = "searchflow-redis-${var.environment}"
  vpc_id            = module.vpc.vpc_id
  subnet_ids        = module.vpc.private_subnets
  engine_version    = "7.0"
  node_type         = var.environment == "production" ? "cache.r6g.large" : "cache.t3.medium"
  num_cache_nodes   = var.environment == "production" ? 3 : 1

  tags = {
    Environment = var.environment
  }
}

# Monitoring
module "monitoring" {
  source = "./modules/monitoring"

  cluster_name = module.kubernetes.cluster_name
  environment  = var.environment

  enable_prometheus = true
  enable_grafana    = true

  tags = {
    Environment = var.environment
  }
}
