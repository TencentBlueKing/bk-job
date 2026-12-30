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

package com.tencent.bk.job.manage.model;

import com.tencent.bk.job.common.model.vo.TaskTargetVO;
import com.tencent.bk.job.manage.model.web.request.TaskTemplateCreateUpdateReq;
import com.tencent.bk.job.manage.model.web.vo.task.TaskFileSourceInfoVO;
import com.tencent.bk.job.manage.model.web.vo.task.TaskFileStepVO;
import com.tencent.bk.job.manage.model.web.vo.task.TaskStepVO;
import jakarta.validation.Validation;
import jakarta.validation.Validator;
import jakarta.validation.ValidatorFactory;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.NullAndEmptySource;
import org.junit.jupiter.params.provider.ValueSource;

import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

class FileSourceVariableValidationTest {

    private static ValidatorFactory factory;
    private static Validator validator;

    @BeforeAll
    static void setUp() {
        factory = Validation.buildDefaultValidatorFactory();
        validator = factory.getValidator();
    }

    @AfterAll
    static void tearDown() {
        factory.close();
    }

    @DisplayName("直接选择主机时变量可为空，引用变量时允许合法名称")
    @ParameterizedTest
    @NullAndEmptySource
    @ValueSource(strings = {"_", "host_list1", "_Host2", "abcdefghijabcdefghijabcdefghij"})
    void validVariableName(String name) {
        assertThat(validator.validateValue(TaskTargetVO.class, "variable", name)).isEmpty();
    }

    @DisplayName("拒绝数字开头、包含非法字符或超过30个字符的变量名")
    @ParameterizedTest
    @ValueSource(strings = {"1host", "host-name", "host list", "host\n", "abcdefghijabcdefghijabcdefghijk"})
    void invalidVariableName(String name) {
        assertThat(validator.validateValue(TaskTargetVO.class, "variable", name))
            .extracting(violation -> violation.getMessageTemplate())
            .containsExactly("{validation.constraints.InvalidGlobalVarName.message}");
    }

    @Test
    @DisplayName("作业模板保存时校验文件步骤中的源服务器变量")
    void validateTemplateFileSource() {
        TaskTemplateCreateUpdateReq request = templateWithFileSource("<b>host</b>");

        assertThat(validator.validate(request))
            .extracting(violation -> violation.getPropertyPath().toString())
            .containsOnly("steps[0].fileStepInfo.fileSourceList[0].host.variable");
    }

    @Test
    @DisplayName("存量源服务器变量名不合法时，保留文件步骤应拒绝，删除步骤应允许保存")
    void validateExistingFileStepOnUpdate() {
        TaskTemplateCreateUpdateReq request = templateWithFileSource("host-name");
        request.setId(1L);
        request.setName("更新模板");
        TaskStepVO step = request.getSteps().get(0);
        step.setId(2L);
        step.setDelete(0);

        assertThat(validator.validate(request))
            .extracting(violation -> violation.getPropertyPath().toString())
            .containsExactly("steps[0].fileStepInfo.fileSourceList[0].host.variable");

        step.setDelete(1);
        assertThat(validator.validate(request)).isEmpty();
        request.validate();
    }

    private TaskTemplateCreateUpdateReq templateWithFileSource(String variable) {
        TaskTargetVO host = new TaskTargetVO();
        host.setVariable(variable);
        TaskFileSourceInfoVO source = new TaskFileSourceInfoVO();
        source.setHost(host);
        TaskFileStepVO fileStep = new TaskFileStepVO();
        fileStep.setFileSourceList(List.of(source));
        TaskStepVO step = new TaskStepVO();
        step.setType(2);
        step.setFileStepInfo(fileStep);
        TaskTemplateCreateUpdateReq request = new TaskTemplateCreateUpdateReq();
        request.setSteps(List.of(step));
        return request;
    }
}
