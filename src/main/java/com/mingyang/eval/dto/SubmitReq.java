package com.mingyang.eval.dto;

import lombok.Data;

import java.util.List;
import java.util.Map;

@Data
public class SubmitReq {
    private Long taskId;
    private Integer overall;
    private String tagsGood;
    private String tagsImprove;
    private List<Item> scores;
    private Map<String, String> answers;

    @Data
    public static class Item {
        private Long indicatorId;
        private Integer score;
    }
}