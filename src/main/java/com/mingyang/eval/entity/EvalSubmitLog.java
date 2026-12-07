package com.mingyang.eval.entity;

import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;

@Data
@TableName("eval_submit_log")
public class EvalSubmitLog {
    private Long id;
    private Long taskId;
    private Long studentId;
    private LocalDateTime submitTime;
}
