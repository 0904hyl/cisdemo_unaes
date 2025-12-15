package com.bs.cisdemo;
import android.text.InputFilter;
import android.text.Spanned;

public class HexInputFilter implements InputFilter {
    @Override
    public CharSequence filter(CharSequence source, int start, int end, Spanned dest, int dstart, int dend) {
        for (int i = start; i < end; i++) {
            char c = source.charAt(i);
            // 检查字符是否是有效的十六进制字符
            if (!isHexCharacter(c)) {
                return ""; // 返回空字符串，表示不允许输入该字符
            }
        }
        return null; // 允许输入
    }

    private boolean isHexCharacter(char c) {
        return (c >= '0' && c <= '9') || (c >= 'A' && c <= 'F') || (c >= 'a' && c <= 'f');
    }
}