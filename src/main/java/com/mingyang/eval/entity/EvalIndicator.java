package com.mingyang.eval.entity;

import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;

@Data
@TableName("eval_indicator")
public class EvalIndicator {
    private Long id;
    private Long termId;
    private String category;
    private Integer questionNo;
    private String name;
    private Integer weight;
    private BigDecimal maxScore;
    private Integer sort;
    private Integer status;
}
