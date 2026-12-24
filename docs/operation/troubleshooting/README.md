# 疑难问题排查

## [容器化部署下 Java 服务内存调优](java_container_memory.md)

如果容器长时间运行后异常重启，存活探针报 `connection refused`，且重启前内存缓慢增长至上限，如何核对重启原因并判断是否适合试调 `MALLOC_ARENA_MAX`？
