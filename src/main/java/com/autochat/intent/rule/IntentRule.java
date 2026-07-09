package com.autochat.intent.rule;

import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.util.List;
import java.util.regex.Pattern;

/**
 * 意图匹配规则
 */
@Data
@NoArgsConstructor
@AllArgsConstructor
public class IntentRule {

    private Pattern pattern;
    private String intent;
    private int priority;
    private double confidence;
    private List<String> entityGroups;
}
