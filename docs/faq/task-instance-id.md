# 获取当前作业执行实例 ID FAQ

## 1. 作业脚本中有内置变量可以获取当前 taskid 吗？

当前脚本魔法变量没有直接提供本次作业执行实例 ID 的变量。这里的 taskid 指 `taskInstanceId`，不是作业模板 ID、执行方案 ID 或步骤执行实例 ID。

通知模板支持 `{{ task.id }}`，在作业执行结果通知中，它的值是本次作业执行实例 ID；但这是通知模板占位符，不能直接用于脚本。自行定义一个名为 `taskid` 的全局变量，也不会自动填入当前执行实例 ID。

## 2. 不修改作业平台，有办法在脚本中获取吗？

可以利用当前下发脚本的文件名获取，但这是一种依赖内部实现的变通办法，不属于正式的内置变量接口。

当前脚本文件名包含作业执行实例 ID 和步骤执行实例 ID：

```text
bk_gse_script_<作业执行实例ID>_<步骤执行实例ID>.sh
```

需要包装脚本处理全局变量时，实际执行的文件名为：

```text
bk_gse_script_<作业执行实例ID>_<步骤执行实例ID>_wrapper.sh
```

在 JOB 直接下发执行的 Bash 脚本中，可以通过 `$0` 获取脚本路径，再解析文件名：

```bash
#!/bin/bash

script_name=${0##*/}

if [[ "$script_name" =~ ^bk_gse_script_([0-9]+)_([0-9]+)(_wrapper)?\.sh$ ]]; then
    task_instance_id=${BASH_REMATCH[1]}
    step_instance_id=${BASH_REMATCH[2]}
else
    echo "无法从当前脚本名获取 JOB 执行实例 ID" >&2
    exit 1
fi

echo "taskInstanceId=${task_instance_id}"
echo "stepInstanceId=${step_instance_id}"
```

使用时注意：

- 示例要求使用 Bash，不适用于所有脚本语言或 Shell 解释器。
- 应放在 JOB 直接下发的脚本中。如果该脚本又调用用户自己的子脚本，子脚本的 `$0` 不再是上述文件名，应由上层解析后传入。
- 文件名是内部实现细节，不是长期兼容接口；使用前及升级后应在实际部署环境中验证。
- 示例在无法识别文件名时退出，避免把错误的值当成当前执行实例 ID。请结合业务要求决定是否终止后续操作。

## 3. 如果需要长期稳定支持，必须新增环境变量吗？

不一定需要新增默认环境变量。平台可以沿用现有 `job_import` 魔法变量机制，显式提供当前作业执行实例 ID。

执行引擎的变量解析上下文已经持有当前任务实例，具备取得该 ID 的条件；但要通过正式的魔法变量供用户引用，仍需要平台新增支持。当前不能通过自行编写一个新的 `job_import` 变量名实现。

## 相关说明

- [魔法变量使用说明](../../src/frontend/src/views/task-manage/common/variable-use-guide/magic-variable.md)
- [脚本下发实现](../../src/backend/job-execute/service-job-execute/src/main/java/com/tencent/bk/job/execute/engine/executor/ScriptGseTaskStartCommand.java)：`buildScriptFileNamePrefix` 生成包含执行实例 ID 的文件名前缀，`buildRequestWithConstParamOnly` 和 `buildRequestWithChangeableParam` 生成包装脚本。
- [内置变量解析器](../../src/backend/job-execute/service-job-execute/src/main/java/com/tencent/bk/job/execute/engine/variable/JobBuildInVariableResolver.java)
- [变量解析上下文](../../src/backend/job-execute/service-job-execute/src/main/java/com/tencent/bk/job/execute/engine/variable/VariableResolveContext.java)
- [通知模板变量赋值](../../src/backend/job-execute/service-job-execute/src/main/java/com/tencent/bk/job/execute/service/impl/NotifyServiceImpl.java)：`getTemplateVariablesMap` 将 `task.id` 填为作业执行实例 ID。
