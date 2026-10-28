package com.kun.service.book.mq.bo;

import lombok.AllArgsConstructor;
import lombok.Data;

@Data
@AllArgsConstructor
public class RatingDelta {
    private Integer totalScoreDelta;
    private Integer ratingCountDelta;

    public void addScore(int score) {
        this.totalScoreDelta += score;
    }

    public void incrementCount() {
        this.ratingCountDelta += 1;
    }
}