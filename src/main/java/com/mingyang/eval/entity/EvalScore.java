package com.mingyang.eval.entity;

import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;

@Data
@TableName("eval_score")
public class EvalScore {
    private Long id;
    private Long recordId;
    private Long indicatorId;
    private BigDecimal score;
}
