package com.mingyang.eval.entity;

import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;

@Data
@TableName("eval_task")
public class EvalTask {
    private Long id;
    private Long termId;
    private Long teachingId;
    private Long classId;
    private Long teacherId;
    private LocalDateTime startTime;
    private LocalDateTime endTime;
    private Integer anonymous;
    private Integer status;
    private Long createdBy;
    private LocalDateTime createdAt;
}
