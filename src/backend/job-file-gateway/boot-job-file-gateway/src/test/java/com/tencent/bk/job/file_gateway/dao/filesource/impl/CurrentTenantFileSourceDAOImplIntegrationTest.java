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
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

import java.sql.SQLException;
import java.util.ArrayList;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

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
    @DisplayName("非归属业务更新和删除均不影响文件源及共享关系")
    void writesRequireOwner() {
        FileSourceDTO source = fileSourceDAO.getFileSourceById(12);
        source.setAppId(APP_ID);
        source.setAlias("changed");
        source.setShareToAllApp(false);
        source.setSharedAppIdList(new ArrayList<>(List.of(3L)));
        assertThat(fileSourceDAO.updateFileSource(source)).isZero();
        assertThat(fileSourceDAO.deleteFileSourceById(APP_ID, 12)).isZero();
        FileSourceDTO unchanged = fileSourceDAO.getFileSourceById(12);
        assertThat(unchanged.getAppId()).isEqualTo(2L);
        assertThat(unchanged.getAlias()).isNull();
        assertThat(unchanged.getShareToAllApp()).isTrue();
        assertThat(unchanged.getSharedAppIdList()).isEmpty();

        source.setAppId(2L);
        assertThat(fileSourceDAO.updateFileSource(source)).isOne();
        assertThat(fileSourceDAO.getFileSourceById(12).getSharedAppIdList()).containsExactly(3L);

        // 仅变更共享对象，主表业务字段保持不变。
        source.setSharedAppIdList(new ArrayList<>(List.of(APP_ID)));
        assertThat(fileSourceDAO.updateFileSource(source)).isOne();
        assertThat(fileSourceDAO.getFileSourceById(12).getSharedAppIdList()).containsExactly(APP_ID);
        assertThat(fileSourceDAO.deleteFileSourceById(2L, 12)).isOne();
    }

    @Test
    @DisplayName("重建共享关系失败时回滚主表和原共享范围")
    @Transactional(propagation = Propagation.NOT_SUPPORTED)
    @Sql(statements = {
        "INSERT INTO job_file_gateway.file_source (id, tenant_id, app_id, code, public, share_to_all_app, enable) "
            + "VALUES (14, 'default', 1, 'rollback', TRUE, FALSE, TRUE)",
        "INSERT INTO job_file_gateway.file_source_share VALUES (14, 1), (14, 2)"
    })
    @Sql(statements = {
        "DELETE FROM job_file_gateway.file_source_share WHERE file_source_id = 14",
        "DELETE FROM job_file_gateway.file_source WHERE id = 14"
    }, executionPhase = Sql.ExecutionPhase.AFTER_TEST_METHOD)
    void rollbackWhenShareUpdateFails() {
        FileSourceDTO source = fileSourceDAO.getFileSourceById(14);
        source.setAlias("changed");
        // 同一共享对象重复插入，触发共享表主键冲突。
        source.setSharedAppIdList(new ArrayList<>(List.of(3L, 3L)));
        assertThatThrownBy(() -> fileSourceDAO.updateFileSource(source))
            .hasRootCauseInstanceOf(SQLException.class);
        FileSourceDTO original = fileSourceDAO.getFileSourceById(14);
        assertThat(original.getAlias()).isNull();
        assertThat(original.getSharedAppIdList()).containsExactly(2L);
    }

    @Test
    @DisplayName("有效归属业务为空时总数为零且列表为空")
    void emptyOwnerAppIds() {
        assertThat(fileSourceDAO.countAvailableLikeFileSource(APP_ID, null, null, List.of())).isZero();
        assertThat(fileSourceDAO.listAvailableFileSource(APP_ID, null, null, 0, 2, List.of())).isEmpty();
    }
}
