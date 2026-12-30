/*
 * Tencent is pleased to support the open source community by making BK-JOB蓝鲸智云作业平台 available.
 *
 * Copyright (C) 2021 Tencent.  All rights reserved.
 *
 * BK-JOB蓝鲸智云作业平台 is licensed under the MIT License.
 *
 * License for BK-JOB蓝鲸智云作业平台:
 * --------------------------------------------------------------------
 * Permission is hereby granted, free of charge, to any person obtaining a copy of this software and associated
 * documentation files (the "Software"), to deal in the Software without restriction, including without limitation
 * the rights to use, copy, modify, merge, publish, distribute, sublicense, and/or sell copies of the Software, and
 * to permit persons to whom the Software is furnished to do so, subject to the following conditions:
 *
 * The above copyright notice and this permission notice shall be included in all copies or substantial portions of
 * the Software.
 *
 * THE SOFTWARE IS PROVIDED "AS IS", WITHOUT WARRANTY OF ANY KIND, EXPRESS OR IMPLIED, INCLUDING BUT NOT LIMITED TO
 * THE WARRANTIES OF MERCHANTABILITY, FITNESS FOR A PARTICULAR PURPOSE AND NONINFRINGEMENT. IN NO EVENT SHALL THE
 * AUTHORS OR COPYRIGHT HOLDERS BE LIABLE FOR ANY CLAIM, DAMAGES OR OTHER LIABILITY, WHETHER IN AN ACTION OF
 * CONTRACT, TORT OR OTHERWISE, ARISING FROM, OUT OF OR IN CONNECTION WITH THE SOFTWARE OR THE USE OR OTHER DEALINGS
 * IN THE SOFTWARE.
 */

package com.tencent.bk.job.manage.service;

import com.tencent.bk.job.common.model.PageData;
import com.tencent.bk.job.common.model.User;
import com.tencent.bk.job.manage.api.common.constants.JobResourceStatusEnum;
import com.tencent.bk.job.manage.api.common.constants.script.ScriptTypeEnum;
import com.tencent.bk.job.manage.api.common.constants.task.TaskScriptSourceEnum;
import com.tencent.bk.job.manage.model.dto.ScriptBasicDTO;
import com.tencent.bk.job.manage.model.dto.ScriptDTO;
import com.tencent.bk.job.manage.model.dto.ScriptSyncTemplateStepDTO;
import com.tencent.bk.job.manage.model.dto.SyncScriptResultDTO;
import com.tencent.bk.job.manage.model.dto.TagDTO;
import com.tencent.bk.job.manage.model.dto.TemplateStepIDDTO;
import com.tencent.bk.job.manage.model.dto.script.ScriptCitedTaskPlanDTO;
import com.tencent.bk.job.manage.model.dto.script.ScriptCitedTaskTemplateDTO;
import com.tencent.bk.job.manage.model.query.ScriptQuery;
import com.tencent.bk.job.manage.model.web.vo.TagCountVO;

import java.util.Collection;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * 脚本管理通用实现
 */
public interface ScriptManager {

    /**
     * 查询模板和执行方案引用的脚本 ID，按脚本来源分组去重，不包含手工录入的脚本。
     *
     * @param templateIds 所选模板 ID 列表
     * @param planIds     所选执行方案 ID 列表
     * @return 业务脚本（CITING）和公共脚本（PUBLIC）的 ID 集合，无引用的来源不返回
     */
    Map<TaskScriptSourceEnum, Set<String>> listReferencedScriptIds(List<Long> templateIds, List<Long> planIds);

    /**
     * 统计指定脚本 ID 中属于当前租户的公共脚本数量。
     */
    int countPublicScriptsByIds(String tenantId, Set<String> scriptIds);

    /**
     * 根据ID查询脚本版本
     *
     * @param appId           业务ID
     * @param scriptVersionId 脚本ID
     * @return 脚本版本
     */
    ScriptDTO getScriptVersion(Long appId, Long scriptVersionId);

    /**
     * 根据ID查询脚本版本
     *
     * @param appId    业务ID
     * @param scriptId 脚本ID
     * @param version  脚本版本
     * @return 脚本版本
     */
    ScriptDTO getByScriptIdAndVersion(Long appId, String scriptId, String version);


    /**
     * 根据ID查询脚本版本
     *
     * @param scriptVersionId 脚本版本ID
     * @return 脚本
     */
    ScriptDTO getScriptVersion(Long scriptVersionId);

    /**
     * 根据ID批量查询脚本版本，不存在的版本不会出现在结果中
     *
     * @param scriptVersionIds 脚本版本ID集合
     * @return 脚本版本ID到脚本版本的映射
     */
    Map<Long, ScriptDTO> batchGetScriptVersionsByIds(Collection<Long> scriptVersionIds);

    /**
     * 根据scriptId查询脚本
     *
     * @param appId    业务ID
     * @param scriptId 脚本ID
     * @return 脚本
     */
    ScriptDTO getScript(Long appId, String scriptId);

    /**
     * 根据scriptId查询脚本
     *
     * @param scriptId 脚本ID
     * @return 脚本
     */
    ScriptDTO getScriptByScriptId(String scriptId);

    /**
     * 根据scriptIds批量查询脚本基础信息
     *
     * @param scriptIds 脚本ID集合
     * @return 脚本
     */
    List<ScriptBasicDTO> listScriptBasicInfoByScriptIds(Collection<String> scriptIds);

    /**
     * 根据脚本ID查询所有版本的脚本
     *
     * @param appId    业务ID
     * @param scriptId 脚本ID
     * @return 脚本版本列表
     */
    List<ScriptDTO> listScriptVersion(Long appId, String scriptId);

    /**
     * 分页查询脚本列表
     *
     * @param scriptQuery 查询条件
     * @return 分页脚本列表
     */
    PageData<ScriptDTO> listPageScript(ScriptQuery scriptQuery);

    /**
     * 根据条件查询脚本
     *
     * @param scriptQuery 查询条件
     * @return 脚本列表
     */
    List<ScriptDTO> listScripts(ScriptQuery scriptQuery);

    /**
     * 创建脚本
     *
     * @param script 脚本信息
     */
    ScriptDTO createScript(ScriptDTO script);

    /**
     * 创建脚本版本
     *
     * @param scriptVersion 脚本版本
     */
    ScriptDTO createScriptVersion(ScriptDTO scriptVersion);

    /**
     * 更新脚本版本
     *
     * @param scriptVersion 脚本版本
     */
    ScriptDTO updateScriptVersion(ScriptDTO scriptVersion);

    /**
     * 删除脚本
     *
     * @param appId    业务ID
     * @param scriptId 脚本ID
     */
    void deleteScript(Long appId, String scriptId);

    /**
     * 删除脚本版本
     *
     * @param appId           业务ID
     * @param scriptVersionId 脚本版本ID
     */
    void deleteScriptVersion(Long appId, Long scriptVersionId);

    /**
     * 上线脚本
     *
     * @param appId           业务ID
     * @param scriptId        脚本ID
     * @param scriptVersionId 脚本版本ID
     */
    void publishScript(Long appId, String scriptId, Long scriptVersionId);

    /**
     * 下线脚本
     *
     * @param appId           业务ID
     * @param scriptId        脚本ID
     * @param scriptVersionId 脚本版本ID
     */
    void disableScript(Long appId, String scriptId, Long scriptVersionId);

    /**
     * 批量获取脚本的在线版本
     *
     * @param scriptIdList 脚本ID列表
     * @return 脚本信息
     */
    Map<String, ScriptDTO> batchGetOnlineScriptVersionByScriptIds(List<String> scriptIdList);

    /**
     * 更新脚本描述
     *
     * @param operator 操作人
     * @param appId    业务ID
     * @param scriptId 脚本ID
     * @param desc     脚本描述
     */
    ScriptDTO updateScriptDesc(String operator, Long appId, String scriptId, String desc);

    /**
     * 更新脚本名称
     *
     * @param operator 操作人
     * @param appId    业务ID
     * @param scriptId 脚本ID
     * @param newName  脚本名称
     */
    ScriptDTO updateScriptName(User operator, Long appId, String scriptId, String newName);

    /**
     * 更新脚本标签
     *
     * @param operator 操作人
     * @param appId    业务ID
     * @param scriptId 脚本ID
     * @param tags     脚本标签列表
     */
    ScriptDTO updateScriptTags(String operator, Long appId, String scriptId, List<TagDTO> tags);

    /**
     * 根据脚本名称模糊查询业务下的脚本名
     *
     * @param appId   业务ID
     * @param keyword 关键字
     * @return 脚本名称列表
     */
    List<String> listScriptNames(Long appId, String keyword);

    /**
     * 根据脚本名称模糊查询业务下的公共脚本名
     *
     * @param tenantId 租户 ID
     * @param keyword  关键字
     * @return 脚本名称列表
     */
    List<String> listPublicScriptNames(String tenantId, String keyword);

    /**
     * 获取已上线脚本列表
     *
     * @param appId 业务ID
     * @return 脚本列表
     */
    List<ScriptDTO> listOnlineScriptForApp(long appId);

    /**
     * 获取已上线公共脚本列表
     *
     * @param tenantId 租户
     * @return 脚本列表
     */
    List<ScriptDTO> listOnlinePublicScript(String tenantId);

    /**
     * 获取脚本已上线脚本版本
     *
     * @param appId    业务 ID
     * @param scriptId 脚本 ID
     * @return 已上线版本，如果没有返回null
     */
    ScriptDTO getOnlineScriptVersionByScriptId(long appId, String scriptId);

    /**
     * 获取脚本已上线脚本版本
     *
     * @param scriptId 脚本 ID
     * @return 已上线版本，如果没有返回null
     */
    ScriptDTO getOnlineScriptVersionByScriptId(String scriptId);

    /**
     * 分页查询脚本版本列表
     *
     * @param scriptQuery 查询条件
     * @return 脚本版本分页
     */
    PageData<ScriptDTO> listPageScriptVersion(ScriptQuery scriptQuery);

    /**
     * 获取引用脚本的模板与步骤
     *
     * @param tenantId 租户ID，校验脚本属于该租户，不属于则返回空列表，为空则不校验
     * @param appId    业务ID
     * @param scriptId 脚本ID
     * @return 引用脚本的模板与步骤
     */
    List<ScriptSyncTemplateStepDTO> listScriptSyncTemplateSteps(String tenantId, Long appId, String scriptId);

    /**
     * 批量同步脚本到作业模板
     *
     * @param user                用户
     * @param appId               业务ID
     * @param scriptId            脚本ID
     * @param syncScriptVersionId 需要同步的脚本版本ID
     * @param templateStepIDs     作业模板与步骤信息
     * @return 同步结果
     */
    List<SyncScriptResultDTO> syncScriptToTaskTemplate(User user,
                                                       Long appId,
                                                       String scriptId,
                                                       Long syncScriptVersionId,
                                                       List<TemplateStepIDDTO> templateStepIDs);

    /**
     * 获取引用脚本的模板数量
     *
     * @param tenantId        租户ID，校验脚本属于该租户，不属于则返回0，为空则不校验
     * @param scriptId        脚本ID
     * @param scriptVersionId 脚本版本ID
     * @return 引用脚本的模板数量
     */
    Integer getScriptTemplateCiteCount(String tenantId, String scriptId, Long scriptVersionId);

    /**
     * 获取引用脚本的执行方案数量
     *
     * @param tenantId        租户ID，校验脚本属于该租户，不属于则返回0，为空则不校验
     * @param scriptId        脚本ID
     * @param scriptVersionId 脚本版本ID
     * @return 引用脚本的执行方案数量
     */
    Integer getScriptTaskPlanCiteCount(String tenantId, String scriptId, Long scriptVersionId);

    /**
     * 获取引用脚本的模板信息
     *
     * @param tenantId        租户ID，校验脚本属于该租户，不属于则返回空列表，为空则不校验
     * @param scriptId        脚本ID
     * @param scriptVersionId 脚本版本ID
     * @return 引用脚本的作业模板
     */
    List<ScriptCitedTaskTemplateDTO> getScriptCitedTemplates(String tenantId, String scriptId, Long scriptVersionId);

    /**
     * 获取引用脚本的执行方案信息
     *
     * @param tenantId        租户ID，校验脚本属于该租户，不属于则返回空列表，为空则不校验
     * @param scriptId        脚本ID
     * @param scriptVersionId 脚本版本ID
     * @return 引用脚本的执行方案
     */
    List<ScriptCitedTaskPlanDTO> getScriptCitedTaskPlans(String tenantId, String scriptId, Long scriptVersionId);

    Integer countScripts(Long appId, ScriptTypeEnum scriptTypeEnum, JobResourceStatusEnum jobResourceStatusEnum);

    Integer countScriptVersions(Long appId, ScriptTypeEnum scriptTypeEnum, JobResourceStatusEnum jobResourceStatusEnum);

    List<String> listScriptIds(Long appId);

    List<String> listPublicScriptIds(String tenantId);

    Integer countCiteScripts(Long appId);

    /**
     * 获取标签关联的脚本数量
     *
     * @param appId 业务 ID
     * @return 标签模版数量
     */
    TagCountVO getTagScriptCount(Long appId);

    /**
     * 获取标签关联的公共脚本数量
     *
     * @param tenantId 租户 ID
     * @return 标签模版数量
     */
    TagCountVO getTagPublicScriptCount(String tenantId);

    /**
     * 当前业务下是否存在任意脚本
     *
     * @param appId 业务 ID
     */
    boolean isExistAnyScript(Long appId);

    /**
     * 当前租户下是否存在任意公共脚本
     *
     * @param tenantId 租户 ID
     */
    boolean isExistAnyPublicScript(String tenantId);

    /**
     * 脚本版本是否被引用
     *
     * @param tenantId        租户ID，校验脚本属于该租户，不属于则视为未被引用，为空则不校验
     * @param scriptId        脚本ID
     * @param scriptVersionId 脚本版本ID
     */
    boolean isScriptReferenced(String tenantId, String scriptId, Long scriptVersionId);

}
