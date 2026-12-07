package com.mingyang.eval.entity;

import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;

@Data
@TableName("eval_term")
public class EvalTerm {
    private Long id;
    private String name;
    private LocalDate startDate;
    private LocalDate endDate;
    private Integer status;
}
