package com.mingyang.eval.entity;

import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;

@Data
@TableName("eval_record")
public class EvalRecord {
    private Long id;
    private Long taskId;
    private Long studentId;
    private String batchNo;
    private BigDecimal totalScore;
    private Integer overall;
    private String tagsGood;
    private String tagsImprove;
    private LocalDateTime submitTime;
    private Integer status;
}
