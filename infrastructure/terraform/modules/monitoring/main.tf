variable "cluster_name" {
  description = "EKS cluster name"
  type        = string
}

variable "environment" {
  description = "Environment name"
  type        = string
}

variable "enable_prometheus" {
  description = "Enable Prometheus"
  type        = bool
  default     = true
}

variable "enable_grafana" {
  description = "Enable Grafana"
  type        = bool
  default     = true
}

variable "tags" {
  description = "Additional tags"
  type        = map(string)
  default     = {}
}

# CloudWatch Log Groups for application logs
resource "aws_cloudwatch_log_group" "searchflow_logs" {
  for_each = toset([
    "storage-service",
    "ingestion-service",
    "search-service",
    "observability-service",
    "api-gateway"
  ])

  name              = "/searchflow/${var.environment}/${each.key}"
  retention_in_days = 30

  tags = merge(var.tags, {
    Name = "/searchflow/${var.environment}/${each.key}"
  })
}

# SNS Topic for alerts
resource "aws_sns_topic" "searchflow_alerts" {
  name = "searchflow-${var.environment}-alerts"

  tags = merge(var.tags, {
    Name = "searchflow-${var.environment}-alerts"
  })
}

resource "aws_sns_topic_subscription" "email_alerts" {
  topic_arn = aws_sns_topic.searchflow_alerts.arn
  protocol  = "email"
  endpoint  = "alerts@searchflow.com"
}

# CloudWatch Dashboards
resource "aws_cloudwatch_dashboard" "searchflow" {
  dashboard_name = "SearchFlow-${var.environment}"

  dashboard_body = jsonencode({
    widgets = [
      {
        type   = "metric"
        x      = 0
        y      = 0
        width  = 12
        height = 6
        properties = {
          metrics = [
            ["AWS/EKS", "node_cpu_utilization", "ClusterName", var.cluster_name],
            ["AWS/EKS", "node_memory_utilization", "ClusterName", var.cluster_name]
          ]
          period = 300
          stat   = "Average"
          region = "us-east-1"
          title  = "Cluster Resource Utilization"
        }
      },
      {
        type   = "metric"
        x      = 12
        y      = 0
        width  = 12
        height = 6
        properties = {
          metrics = [
            ["AWS/ApplicationELB", "RequestCount", "LoadBalancer", "searchflow-${var.environment}"],
            ["AWS/ApplicationELB", "TargetResponseTime", "LoadBalancer", "searchflow-${var.environment}"]
          ]
          period = 60
          stat   = "Sum"
          region = "us-east-1"
          title  = "API Gateway Traffic"
        }
      },
      {
        type   = "log"
        x      = 0
        y      = 6
        width  = 24
        height = 6
        properties = {
          query   = "SOURCE '/searchflow/${var.environment}/search-service' | fields @timestamp, @message | filter @message like /ERROR/ | sort @timestamp desc | limit 100"
          region  = "us-east-1"
          title   = "Recent Errors"
          view    = "table"
        }
      }
    ]
  })
}

# CloudWatch Alarms
resource "aws_cloudwatch_metric_alarm" "high_cpu" {
  alarm_name          = "searchflow-${var.environment}-high-cpu"
  comparison_operator = "GreaterThanThreshold"
  evaluation_periods  = 2
  metric_name         = "node_cpu_utilization"
  namespace           = "AWS/EKS"
  period              = 300
  statistic           = "Average"
  threshold           = 80
  alarm_description   = "This alarm monitors EKS cluster CPU utilization"
  alarm_actions       = [aws_sns_topic.searchflow_alerts.arn]

  dimensions = {
    ClusterName = var.cluster_name
  }

  tags = var.tags
}

resource "aws_cloudwatch_metric_alarm" "high_memory" {
  alarm_name          = "searchflow-${var.environment}-high-memory"
  comparison_operator = "GreaterThanThreshold"
  evaluation_periods  = 2
  metric_name         = "node_memory_utilization"
  namespace           = "AWS/EKS"
  period              = 300
  statistic           = "Average"
  threshold           = 85
  alarm_description   = "This alarm monitors EKS cluster memory utilization"
  alarm_actions       = [aws_sns_topic.searchflow_alerts.arn]

  dimensions = {
    ClusterName = var.cluster_name
  }

  tags = var.tags
}

output "grafana_url" {
  value = "https://grafana.searchflow-${var.environment}.internal"
}

output "cloudwatch_dashboard_url" {
  value = "https://console.aws.amazon.com/cloudwatch/home#dashboards/dashboard/${aws_cloudwatch_dashboard.searchflow.dashboard_name}"
}

output "sns_topic_arn" {
  value = aws_sns_topic.searchflow_alerts.arn
}

output "log_group_names" {
  value = [for lg in aws_cloudwatch_log_group.searchflow_logs : lg.name]
}
