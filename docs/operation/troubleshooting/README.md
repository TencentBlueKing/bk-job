# 疑难问题排查

## [负载回落后 Java 容器内存占用仍然偏高](java_container_memory.md)

对比进程常驻内存与 JVM 堆使用量，判断是否适合在单个模块试调 `MALLOC_ARENA_MAX`，并验证对内存占用和并发性能的影响。
