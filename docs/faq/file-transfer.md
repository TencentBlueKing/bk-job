# 文件分发 FAQ

## 1. 如何一次分发多个目录下的同名文件？

先在源服务器上将需要分发的文件复制到一个专用目录，再通过作业平台分发整个目录。

假设 `/data/apps/` 下部署了订单服务（`order`）和支付服务（`payment`），两个服务的配置文件都叫 `application.yaml`。

1. 在源服务器上新建一个空目录，例如 `/data/job-transfer/`。在作业的前置脚本中用 `/data/apps/*/config/application.yaml` 匹配配置文件，复制时保留各服务的目录结构，避免同名文件相互覆盖：

    ```text
    /data/job-transfer/
    ├── order/config/application.yaml
    └── payment/config/application.yaml
    ```

2. 确认目录中只有本次需要分发的文件。在文件分发步骤中，选择该源服务器，将源文件路径填写为 `/data/job-transfer/`。路径末尾的 `/` 表示分发整个目录。
