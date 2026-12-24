# 容器化部署下 Java 服务内存调优

## 适用场景

如果作业平台的 Java 服务容器长时间运行后异常重启，且 Pod 事件中出现以下存活探针（Liveness Probe）报错，请查看该容器从启动到重启前的内存曲线：

```text
Liveness probe failed: Get "http://<Pod IP>:<端口>/actuator/health/liveness": dial tcp <Pod IP>:<端口>: connect: connection refused
```

如果内存占用在运行期间缓慢增长，重启前达到或接近容器内存上限（Memory Limit），即使容器上次终止原因不是 `OOMKilled`，应用日志中也没有 `OutOfMemoryError`，仍建议按以下步骤排查。

## 确认重启原因

1. 对照同一 Pod 的事件时间、容器上次终止时间和应用日志，确认探针报错发生在重启前还是重启后。`connection refused` 只表示探测时连接被拒绝，先核对探测端口与服务实际监听端口，并检查当时进程是否已退出。
2. 查找包含 `failed liveness probe, will be restarted` 的 `Killing` 事件。存活探针连续失败达到 `failureThreshold` 后，kubelet 会按重启策略处理该容器，无需发生 OOM。单条探针失败记录不足以确认重启原因，也不能证明内存占满导致了探针失败。

## 判断是否适合调优

对比同一容器在相近业务负载下的内存占用、Java 进程常驻内存（RSS）和 JVM 垃圾回收（GC）后的堆使用量。如果有多次重启记录，检查每次重启后是否都出现相同的缓慢增长趋势。

- 如果容器内存占用增长而进程 RSS 稳定，先检查文件页缓存等占用。
- 如果多轮 GC 后堆使用量的低点持续升高，优先排查缓存条目数、过期和淘汰策略、对象引用等。`MALLOC_ARENA_MAX` 不能限制应用缓存大小，也不能修复内存泄漏。
- 如果 GC 后堆使用量相对稳定而 RSS 持续增长，检查 JVM 已提交的堆内存、直接缓冲区和线程数等是否也在增长。排除这些因素后，确认进程使用 glibc 的内存分配器，再考虑试调 `MALLOC_ARENA_MAX`。使用 musl、jemalloc 等其他分配器时不适用。

## 调整单个服务的内存分配区数量

glibc 可以使用多个内存分配区（arena）减少多线程分配内存时的锁竞争。释放的内存可能留在各个分配区内供后续复用，未立即归还给操作系统。降低分配区数量上限可能减少这部分内存占用，但也可能增加高并发下的锁竞争。

先确认当前 Helm Chart 支持目标模块的 `extraEnv`。以 `job-manage` 为例，在部署使用的 Values 中为该模块添加以下环境变量。若已有 `extraEnv` 列表，保留其他条目；若已有同名变量，直接修改其值，避免重复配置。

```yaml
manageConfig:
  extraEnv:
    - name: MALLOC_ARENA_MAX
      value: "8"
```

`8` 仅为示例，不是统一推荐值。根据该模块的并发负载和压测结果选择上限，不要一次调整所有服务。该参数在进程启动时生效，变更前应评估 Pod 更新对业务的影响。

## 验证与回退

1. 部署前检查渲染结果，确认目标业务容器的 `env` 中只有一条 `MALLOC_ARENA_MAX`，且其他环境变量未被覆盖。部署后确认新 Pod 已就绪，目标容器的环境变量与预期一致。
2. 在相近业务负载下，至少观察一个原有故障复现周期。对比调整前后的 RSS 和容器内存增长趋势，检查存活探针是否仍报错、容器是否再次异常重启，同时对比请求延迟和吞吐量。不要把重启后短暂的内存下降当作调优效果。
3. 如果内存占用没有明显改善，或请求延迟上升、吞吐量下降，恢复该变量原值；原先未配置时只移除该条目。重新部署受影响的服务，确认指标恢复，并继续排查其他内存占用来源。

参考：[Kubernetes 存活探针](https://kubernetes.io/docs/tasks/configure-pod-container/configure-liveness-readiness-startup-probes/)、[glibc 内存分配参数](https://sourceware.org/glibc/manual/latest/html_node/Malloc-Tunable-Parameters.html)、[mallopt(3) 中的 M_ARENA_MAX](https://man7.org/linux/man-pages/man3/mallopt.3.html)。
