package com.mingyang.eval.entity;

import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;

@Data
@TableName("eval_answer")
public class EvalAnswer {
    private Long id;
    private Long recordId;
    private Integer questionNo;
    private String answerText;
}
