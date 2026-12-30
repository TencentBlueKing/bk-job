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

package com.tencent.bk.job.manage.service.impl;

import com.tencent.bk.job.common.constant.JobConstants;
import com.tencent.bk.job.common.i18n.service.MessageI18nService;
import com.tencent.bk.job.manage.api.common.constants.task.TaskScriptSourceEnum;
import com.tencent.bk.job.manage.auth.TemplateAuthService;
import com.tencent.bk.job.manage.dao.ScriptCitedTaskTemplateDAO;
import com.tencent.bk.job.manage.dao.ScriptDAO;
import com.tencent.bk.job.manage.dao.ScriptRelateJobTemplateDAO;
import com.tencent.bk.job.manage.dao.ScriptRelateTaskPlanDAO;
import com.tencent.bk.job.manage.dao.TaskScriptStepDAO;
import com.tencent.bk.job.manage.dao.template.TaskTemplateDAO;
import com.tencent.bk.job.manage.model.dto.ScriptDTO;
import com.tencent.bk.job.manage.model.dto.task.TaskScriptStepDTO;
import com.tencent.bk.job.manage.model.query.ScriptQuery;
import com.tencent.bk.job.manage.service.TagService;
import com.tencent.bk.job.manage.service.template.impl.TemplateScriptStatusUpdateService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;

import java.util.List;
import java.util.Map;
import java.util.Set;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@DisplayName("ScriptManagerImpl 脚本引用查询")
class ScriptManagerImplTest {

    private ScriptDAO scriptDAO;
    private TaskScriptStepDAO templateScriptStepDAO;
    private TaskScriptStepDAO planScriptStepDAO;
    private ScriptManagerImpl scriptManager;

    @BeforeEach
    void setUp() {
        scriptDAO = mock(ScriptDAO.class);
        templateScriptStepDAO = mock(TaskScriptStepDAO.class);
        planScriptStepDAO = mock(TaskScriptStepDAO.class);
        scriptManager = new ScriptManagerImpl(
            scriptDAO, mock(TagService.class), mock(ScriptRelateTaskPlanDAO.class),
            mock(ScriptCitedTaskTemplateDAO.class), mock(ScriptRelateJobTemplateDAO.class),
            templateScriptStepDAO, planScriptStepDAO, mock(TaskTemplateDAO.class),
            mock(TemplateScriptStatusUpdateService.class), mock(TemplateAuthService.class),
            mock(MessageI18nService.class)
        );
    }

    @Test
    @DisplayName("合并模板和未同步方案的引用，按来源分组，同一脚本的不同版本只返回一个 ID")
    void testListReferencedScriptIds() {
        when(templateScriptStepDAO.batchListScriptStepIdByParentIds(List.of(1L))).thenReturn(List.of(
            scriptStep(TaskScriptSourceEnum.CITING, "deploy", 101L),
            scriptStep(TaskScriptSourceEnum.PUBLIC, "check", 201L)
        ));
        when(planScriptStepDAO.batchListScriptStepIdByParentIds(List.of(11L))).thenReturn(List.of(
            scriptStep(TaskScriptSourceEnum.CITING, "deploy", 100L),
            scriptStep(TaskScriptSourceEnum.CITING, "rollback", 301L)
        ));

        Map<TaskScriptSourceEnum, Set<String>> references =
            scriptManager.listReferencedScriptIds(List.of(1L), List.of(11L));

        assertThat(references).isEqualTo(Map.of(
            TaskScriptSourceEnum.CITING, Set.of("deploy", "rollback"),
            TaskScriptSourceEnum.PUBLIC, Set.of("check")
        ));
    }

    @Test
    @DisplayName("公共脚本统计限定当前租户和指定脚本，返回实际匹配数")
    void testCountPublicScriptsByIds() {
        when(scriptDAO.listScripts(any())).thenReturn(List.of(new ScriptDTO()));

        int count = scriptManager.countPublicScriptsByIds("tenant-a", Set.of("check", "deploy"));

        assertThat(count).isEqualTo(1);
        ArgumentCaptor<ScriptQuery> captor = ArgumentCaptor.captor();
        verify(scriptDAO).listScripts(captor.capture());
        ScriptQuery query = captor.getValue();
        assertThat(query.getTenantId()).isEqualTo("tenant-a");
        assertThat(query.getAppId()).isEqualTo(JobConstants.PUBLIC_APP_ID);
        assertThat(query.isPublicScript()).isTrue();
        assertThat(query.getIds()).containsExactlyInAnyOrder("check", "deploy");
    }

    private TaskScriptStepDTO scriptStep(TaskScriptSourceEnum source, String scriptId, long versionId) {
        TaskScriptStepDTO step = new TaskScriptStepDTO();
        step.setScriptSource(source);
        step.setScriptId(scriptId);
        step.setScriptVersionId(versionId);
        return step;
    }
}
