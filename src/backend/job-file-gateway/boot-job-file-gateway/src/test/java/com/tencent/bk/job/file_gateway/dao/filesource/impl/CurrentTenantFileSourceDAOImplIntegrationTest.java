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

package com.tencent.bk.job.file_gateway.dao.filesource.impl;

import com.tencent.bk.job.common.model.User;
import com.tencent.bk.job.common.mysql.MySQLAutoConfiguration;
import com.tencent.bk.job.common.util.JobContextUtil;
import com.tencent.bk.job.file_gateway.config.DbConfig;
import com.tencent.bk.job.file_gateway.dao.filesource.CurrentTenantFileSourceDAO;
import com.tencent.bk.job.file_gateway.dao.filesource.FileSourceTypeDAO;
import com.tencent.bk.job.file_gateway.model.dto.FileSourceDTO;
import io.micrometer.core.instrument.simple.SimpleMeterRegistry;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.TestPropertySource;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.context.jdbc.Sql;
import org.springframework.test.context.jdbc.SqlConfig;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

@SpringBootTest(classes = {
    DbConfig.class, MySQLAutoConfiguration.class, SimpleMeterRegistry.class,
    CurrentTenantFileSourceDAOImpl.class, FileSourceShareDAOImpl.class
})
@ActiveProfiles("test")
@TestPropertySource("classpath:test.properties")
@SqlConfig(dataSource = "job-file-gateway-data-source", encoding = "UTF-8")
@Sql(scripts = "/init_schema.sql", executionPhase = Sql.ExecutionPhase.BEFORE_TEST_CLASS)
@Sql("/init_file_source.sql")
@Transactional
@DisplayName("可用文件源查询")
class CurrentTenantFileSourceDAOImplIntegrationTest {

    private static final long APP_ID = 1L;

    @Autowired
    private CurrentTenantFileSourceDAO fileSourceDAO;

    @MockitoBean
    private FileSourceTypeDAO fileSourceTypeDAO;

    @BeforeEach
    void setUp() {
        JobContextUtil.setUser(new User("default", "admin", "admin"));
    }

    @AfterEach
    void tearDown() {
        JobContextUtil.unsetContext();
    }

    @Test
    @DisplayName("计数和分页前排除归属业务已归档的全业务共享文件源")
    void filterArchivedOwnersBeforePaging() {
        assertThat(fileSourceDAO.listFileSourceOwnerAppIds(APP_ID, null, null))
            .containsExactlyInAnyOrder(1L, 2L, 3L);
        List<Long> validOwnerAppIds = List.of(1L, 2L);
        assertThat(fileSourceDAO.countAvailableLikeFileSource(APP_ID, null, null, validOwnerAppIds)).isEqualTo(2);
        assertThat(fileSourceDAO.listAvailableFileSource(APP_ID, null, null, 0, 2, validOwnerAppIds))
            .extracting(FileSourceDTO::getId).containsExactly(12, 11);
    }

    @Test
    @DisplayName("有效归属业务为空时总数为零且列表为空")
    void emptyOwnerAppIds() {
        assertThat(fileSourceDAO.countAvailableLikeFileSource(APP_ID, null, null, List.of())).isZero();
        assertThat(fileSourceDAO.listAvailableFileSource(APP_ID, null, null, 0, 2, List.of())).isEmpty();
    }
}
