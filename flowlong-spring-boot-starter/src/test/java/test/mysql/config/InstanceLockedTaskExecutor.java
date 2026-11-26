/*
 * Copyright 2023-2025 Licensed under the Dual Licensing
 * website: https://aizuda.com
 */
package test.mysql.config;

import com.aizuda.bpm.engine.FlowLongEngine;
import com.aizuda.bpm.engine.core.FlowCreator;
import com.aizuda.bpm.engine.entity.FlwTask;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

import javax.sql.DataSource;

/**
 * Test-only example of a business-layer per-instance database lock.
 */
@Component
public class InstanceLockedTaskExecutor {
    private final FlowLongEngine flowLongEngine;
    private final JdbcTemplate jdbcTemplate;

    public InstanceLockedTaskExecutor(FlowLongEngine flowLongEngine, DataSource dataSource) {
        this.flowLongEngine = flowLongEngine;
        this.jdbcTemplate = new JdbcTemplate(dataSource);
    }

    @Transactional(rollbackFor = Exception.class)
    public boolean executeTask(Long taskId, FlowCreator flowCreator, Runnable beforeLock, Runnable afterLock) {
        FlwTask task = flowLongEngine.queryService().getTask(taskId);
        if (task == null) {
            throw new IllegalArgumentException("Task does not exist: " + taskId);
        }

        if (beforeLock != null) {
            beforeLock.run();
        }
        // Lock is held by the surrounding transaction until all engine writes commit.
        jdbcTemplate.queryForObject("SELECT id FROM flw_instance WHERE id = ? FOR UPDATE", Long.class, task.getInstanceId());
        if (afterLock != null) {
            afterLock.run();
        }
        return flowLongEngine.executeTask(taskId, flowCreator);
    }
}
