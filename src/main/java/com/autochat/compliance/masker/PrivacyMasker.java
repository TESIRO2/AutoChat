package com.autochat.compliance.masker;

import com.autochat.common.enums.CheckType;
import com.autochat.common.model.CheckResult;
import org.springframework.stereotype.Service;

import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * 隐私脱敏 — 手机号/身份证/银行卡自动脱敏
 */
@Service
public class PrivacyMasker {

    private static final Pattern PHONE_PATTERN = Pattern.compile("1[3-9]\\d{9}");
    private static final Pattern ID_CARD_PATTERN = Pattern.compile("\\d{17}[\\dXx]");
    private static final Pattern BANK_CARD_PATTERN = Pattern.compile("\\d{16,19}");

    public CheckResult check(String text) {
        if (PHONE_PATTERN.matcher(text).find()) {
            return CheckResult.failed(CheckType.PRIVACY_LEAK, "包含手机号", "手机号将自动脱敏");
        }
        if (ID_CARD_PATTERN.matcher(text).find()) {
            return CheckResult.failed(CheckType.PRIVACY_LEAK, "包含身份证号", "身份证号将自动脱敏");
        }
        if (BANK_CARD_PATTERN.matcher(text).find()) {
            return CheckResult.failed(CheckType.PRIVACY_LEAK, "包含银行卡号", "银行卡号将自动脱敏");
        }
        return CheckResult.passed();
    }

    public String mask(String text) {
        String result = text;
        // 手机号脱敏: 138****1234
        result = PHONE_PATTERN.matcher(result).replaceAll(m -> {
            String phone = m.group();
            return phone.substring(0, 3) + "****" + phone.substring(7);
        });
        // 身份证脱敏: 110101********1234
        result = ID_CARD_PATTERN.matcher(result).replaceAll(m -> {
            String id = m.group();
            return id.substring(0, 6) + "********" + id.substring(14);
        });
        // 银行卡脱敏: ****1234
        result = BANK_CARD_PATTERN.matcher(result).replaceAll(m -> {
            String card = m.group();
            return "****" + card.substring(card.length() - 4);
        });
        return result;
    }
}
