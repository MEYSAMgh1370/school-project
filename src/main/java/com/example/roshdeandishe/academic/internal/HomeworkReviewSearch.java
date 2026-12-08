package com.example.roshdeandishe.academic.internal;

final class HomeworkReviewSearch {
    // Match the normalization in the reviewer queue's ListSearch, including its digit variants.
    private static final String WHITESPACE = " \t\n\r\f\u000b\u00a0\u1680\u2000\u2001\u2002\u2003\u2004"
            + "\u2005\u2006\u2007\u2008\u2009\u200a\u2028\u2029\u202f\u205f\u3000\ufeff";
    private static final String MATCH_FROM = "يىئكةأإٱؤ۰۱۲۳۴۵۶۷۸۹٠١٢٣٤٥٦٧٨٩" + WHITESPACE;
    static final String MATCH_TO = "یییکهاااو01234567890123456789" + " ".repeat(WHITESPACE.length());
    private static final String IGNORED = "\u200c\u200d\u200e\u200f\u0640\u0670"
            + "\u064b\u064c\u064d\u064e\u064f\u0650\u0651\u0652\u0653\u0654\u0655\u0656\u0657"
            + "\u0658\u0659\u065a\u065b\u065c\u065d\u065e\u065f";
    static final String TRANSLATE_FROM = MATCH_FROM + IGNORED;

    private HomeworkReviewSearch() {
    }

    static String normalize(String text) {
        StringBuilder normalized = new StringBuilder(text.length());
        for (int index = 0; index < text.length(); index++) {
            char character = text.charAt(index);
            if (IGNORED.indexOf(character) < 0) {
                int replacement = MATCH_FROM.indexOf(character);
                normalized.append(replacement < 0 ? character : MATCH_TO.charAt(replacement));
            }
        }
        return normalized.toString().replaceAll(" +", " ").trim();
    }
}
