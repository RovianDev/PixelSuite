package io.github.pixelsuite;

import android.content.Context;
import android.os.LocaleList;
import android.view.inputmethod.InputMethodInfo;
import android.view.inputmethod.InputMethodManager;
import android.view.inputmethod.InputMethodSubtype;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;

final class CarBoardLangs {
    private CarBoardLangs() {}

    static final String GBOARD_PKG = "com.google.android.inputmethod.latin";

    static final class Lang {
        final String tag;
        final String label;
        final String shortLabel;
        final boolean rtl;
        final boolean hasShiftCase;
        final boolean hangul;
        final String symLabel;
        final String abcLabel;
        final String[][] lower;
        final String[][] upper;

        Lang(String tag, String label, String shortLabel, boolean rtl, boolean hasShiftCase, boolean hangul,
             String symLabel, String abcLabel, String[][] lower, String[][] upper) {
            this.tag = tag; this.label = label; this.shortLabel = shortLabel;
            this.rtl = rtl; this.hasShiftCase = hasShiftCase; this.hangul = hangul;
            this.symLabel = symLabel; this.abcLabel = abcLabel;
            this.lower = lower; this.upper = upper;
        }
    }

    static final String[][] SYM_1 = {
        {"1", "2", "3", "4", "5", "6", "7", "8", "9", "0"},
        {"@", "#", "$", "_", "&", "-", "+", "(", ")", "/"},
        {"*", "\"", "'", ":", ";", "!", "?"}
    };
    static final String[][] SYM_1_AR = {
        {"1", "2", "3", "4", "5", "6", "7", "8", "9", "0"},
        {"@", "#", "$", "_", "&", "-", "+", "(", ")", "/"},
        {"*", "\"", "'", ":", "؛", "!", "؟"}
    };
    static final String[][] SYM_2 = {
        {"~", "`", "|", "•", "√", "π", "÷", "×", "§", "Δ"},
        {"£", "¢", "€", "¥", "^", "°", "=", "{", "}", "\\"},
        {"%", "©", "®", "™", "✓", "[", "]"}
    };
    static final String[][] EMOJI_ROWS = {
        {"😀", "😂", "😍", "🥰", "😎", "🤔", "😭", "😡", "👍", "🙏"},
        {"❤️", "🔥", "✨", "🎉", "👌", "👏", "🚗", "⛽", "📍", "🏠"},
        {"☕", "🍔", "🎵", "📞", "💬", "✅", "⚡", "🌙"}
    };
    static final String[] DIGITS = {"1", "2", "3", "4", "5", "6", "7", "8", "9", "0"};

    private static final String[][] EN_L = {
        {"q", "w", "e", "r", "t", "y", "u", "i", "o", "p"},
        {"a", "s", "d", "f", "g", "h", "j", "k", "l"},
        {"z", "x", "c", "v", "b", "n", "m"}
    };
    private static final String[][] EN_U = upperOf(EN_L);

    private static final String[][] FR_L = {
        {"a", "z", "e", "r", "t", "y", "u", "i", "o", "p"},
        {"q", "s", "d", "f", "g", "h", "j", "k", "l", "m"},
        {"w", "x", "c", "v", "b", "n", "'"}
    };
    private static final String[][] FR_U = upperOf(FR_L);

    private static final String[][] DE_L = {
        {"q", "w", "e", "r", "t", "z", "u", "i", "o", "p", "ü"},
        {"a", "s", "d", "f", "g", "h", "j", "k", "l", "ö", "ä"},
        {"y", "x", "c", "v", "b", "n", "m", "ß"}
    };
    private static final String[][] DE_U = upperOf(DE_L);

    private static final String[][] ES_L = {
        {"q", "w", "e", "r", "t", "y", "u", "i", "o", "p"},
        {"a", "s", "d", "f", "g", "h", "j", "k", "l", "ñ"},
        {"z", "x", "c", "v", "b", "n", "m"}
    };
    private static final String[][] ES_U = upperOf(ES_L);

    private static final String[][] TR_L = {
        {"q", "w", "e", "r", "t", "y", "u", "ı", "o", "p", "ğ", "ü"},
        {"a", "s", "d", "f", "g", "h", "j", "k", "l", "ş", "i"},
        {"z", "x", "c", "v", "b", "n", "m", "ö", "ç"}
    };
    private static final String[][] TR_U = {
        {"Q", "W", "E", "R", "T", "Y", "U", "I", "O", "P", "Ğ", "Ü"},
        {"A", "S", "D", "F", "G", "H", "J", "K", "L", "Ş", "İ"},
        {"Z", "X", "C", "V", "B", "N", "M", "Ö", "Ç"}
    };

    private static final String[][] AR_L = {
        {"ض", "ص", "ث", "ق", "ف", "غ", "ع", "ه", "خ", "ح", "ج"},
        {"ش", "س", "ي", "ب", "ل", "ا", "ت", "ن", "م", "ك", "ط"},
        {"ذ", "ئ", "ء", "ؤ", "ر", "ى", "ة", "و", "ز", "ظ", "د"}
    };
    private static final String[][] AR_U = {
        {"َ", "ً", "ُ", "ٌ", "لإ", "إ", "‘", "÷", "×", "؛", "د"},
        {"ِ", "ٍ", "]", "[", "لأ", "أ", "ـ", "،", "/", ":", "ط"},
        {"~", "ْ", "}", "{", "لآ", "آ", "’", ",", ".", "؟", "ذ"}
    };

    private static final String[][] FA_L = {
        {"ض", "ص", "ث", "ق", "ف", "غ", "ع", "ه", "خ", "ح", "ج", "چ"},
        {"ش", "س", "ی", "ب", "ل", "ا", "ت", "ن", "م", "ک", "گ"},
        {"ظ", "ط", "ز", "ر", "ذ", "د", "پ", "و", "ژ"}
    };
    private static final String[][] FA_U = {
        {"ض", "ص", "ث", "ق", "ف", "غ", "ع", "ه", "خ", "ح", "ج", "چ"},
        {"ش", "س", "ي", "ب", "ل", "آ", "أ", "إ", "ؤ", "ئ", "ة"},
        {"ظ", "ط", "ز", "ر", "ذ", "د", "پ", "و", "ژ"}
    };

    private static final String[][] UR_L = {
        {"ق", "و", "ع", "ر", "ت", "ے", "ء", "ی", "ہ", "پ"},
        {"ا", "س", "د", "ف", "گ", "ح", "ج", "ک", "ل"},
        {"ز", "ش", "چ", "ط", "ب", "ن", "م"}
    };
    private static final String[][] UR_U = {
        {"ْ", "ّ", "ث", "ڑ", "ٹ", "ی", "ئ", "آ", "ھ", "ُ"},
        {"آ", "ص", "ڈ", "ف", "غ", "ح", "ض", "خ", "ل"},
        {"ذ", "ژ", "چ", "ظ", "ب", "ں", "م"}
    };

    private static final String[][] HE_L = {
        {"ק", "ר", "א", "ט", "ו", "ן", "ם", "פ"},
        {"ש", "ד", "ג", "כ", "ע", "י", "ח", "ל", "ך", "ף"},
        {"ז", "ס", "ב", "ה", "נ", "מ", "צ", "ת", "ץ"}
    };

    private static final String[][] RU_L = {
        {"й", "ц", "у", "к", "е", "н", "г", "ш", "щ", "з", "х"},
        {"ф", "ы", "в", "а", "п", "р", "о", "л", "д", "ж", "э"},
        {"я", "ч", "с", "м", "и", "т", "ь", "б", "ю"}
    };
    private static final String[][] RU_U = upperOf(RU_L);

    private static final String[][] UK_L = {
        {"й", "ц", "у", "к", "е", "н", "г", "ш", "щ", "з", "х"},
        {"ф", "і", "в", "а", "п", "р", "о", "л", "д", "ж", "є"},
        {"я", "ч", "с", "м", "и", "т", "ь", "б", "ю"}
    };
    private static final String[][] UK_U = upperOf(UK_L);

    private static final String[][] EL_L = {
        {"ς", "ε", "ρ", "τ", "υ", "θ", "ι", "ο", "π"},
        {"α", "σ", "δ", "φ", "γ", "η", "ξ", "κ", "λ"},
        {"ζ", "χ", "ψ", "ω", "β", "ν", "μ"}
    };
    private static final String[][] EL_U = {
        {"Σ", "Ε", "Ρ", "Τ", "Υ", "Θ", "Ι", "Ο", "Π"},
        {"Α", "Σ", "Δ", "Φ", "Γ", "Η", "Ξ", "Κ", "Λ"},
        {"Ζ", "Χ", "Ψ", "Ω", "Β", "Ν", "Μ"}
    };

    private static final String[][] HI_L = {
        {"ौ", "ै", "ा", "ी", "ू", "ब", "ह", "ग", "द", "ज", "ड"},
        {"ो", "े", "्", "ि", "ु", "प", "र", "क", "त", "च", "ट"},
        {"ं", "म", "न", "व", "ल", "स", "य"}
    };
    private static final String[][] HI_U = {
        {"औ", "ऐ", "आ", "ई", "ऊ", "भ", "ङ", "घ", "ध", "झ", "ढ"},
        {"ओ", "ए", "अ", "इ", "उ", "फ", "ऱ", "ख", "थ", "छ", "ठ"},
        {"ँ", "ण", "ऩ", "श", "ष", "स", "ज्ञ"}
    };

    private static final String[][] BN_L = {
        {"ৌ", "ৈ", "া", "ী", "ূ", "ব", "হ", "গ", "দ", "জ", "ড"},
        {"ো", "ে", "্", "ি", "ু", "প", "র", "ক", "ত", "চ", "ট"},
        {"ং", "ম", "ন", "ব", "ল", "স", "য"}
    };
    private static final String[][] BN_U = {
        {"ঔ", "ঐ", "আ", "ঈ", "ঊ", "ভ", "ঙ", "ঘ", "ধ", "ঝ", "ঢ"},
        {"ও", "এ", "অ", "ই", "উ", "ফ", "ড়", "খ", "থ", "ছ", "ঠ"},
        {"ঁ", "ণ", "শ", "ষ", "য়", "ৎ", "ঞ"}
    };

    private static final String[][] KO_L = {
        {"ㅂ", "ㅈ", "ㄷ", "ㄱ", "ㅅ", "ㅛ", "ㅕ", "ㅑ", "ㅐ", "ㅔ"},
        {"ㅁ", "ㄴ", "ㅇ", "ㄹ", "ㅎ", "ㅗ", "ㅓ", "ㅏ", "ㅣ"},
        {"ㅋ", "ㅌ", "ㅊ", "ㅍ", "ㅠ", "ㅜ", "ㅡ"}
    };
    private static final String[][] KO_U = {
        {"ㅃ", "ㅉ", "ㄸ", "ㄲ", "ㅆ", "ㅛ", "ㅕ", "ㅑ", "ㅒ", "ㅖ"},
        {"ㅁ", "ㄴ", "ㅇ", "ㄹ", "ㅎ", "ㅗ", "ㅓ", "ㅏ", "ㅣ"},
        {"ㅋ", "ㅌ", "ㅊ", "ㅍ", "ㅠ", "ㅜ", "ㅡ"}
    };

    private static final HashMap<String, String[]> ALTS = new HashMap<String, String[]>();
    static {
        ALTS.put("a", new String[]{"á", "à", "â", "ä", "ã", "å", "æ", "ā"});
        ALTS.put("e", new String[]{"é", "è", "ê", "ë", "ē", "ę"});
        ALTS.put("i", new String[]{"í", "ì", "î", "ï", "ī", "ı"});
        ALTS.put("o", new String[]{"ó", "ò", "ô", "ö", "õ", "ø", "œ"});
        ALTS.put("u", new String[]{"ú", "ù", "û", "ü", "ū"});
        ALTS.put("c", new String[]{"ç", "ć", "č"});
        ALTS.put("n", new String[]{"ñ", "ń", "ň"});
        ALTS.put("s", new String[]{"ß", "ś", "š", "ş"});
        ALTS.put("g", new String[]{"ğ", "ģ"});
        ALTS.put("z", new String[]{"ž", "ź", "ż"});
        ALTS.put("y", new String[]{"ý", "ÿ"});
        ALTS.put("l", new String[]{"ł", "ĺ"});
        ALTS.put("d", new String[]{"ď", "đ"});
        ALTS.put("r", new String[]{"ř", "ŕ"});
        ALTS.put("t", new String[]{"ť", "ț"});
        ALTS.put("ا", new String[]{"أ", "إ", "آ", "ٱ", "ى", "لا"});
        ALTS.put("ي", new String[]{"ى", "ئ", "ی"});
        ALTS.put("ه", new String[]{"ة", "ھ"});
        ALTS.put("و", new String[]{"ؤ"});
        ALTS.put("ك", new String[]{"ک", "گ"});
        ALTS.put("ت", new String[]{"ة", "ث"});
        ALTS.put("ل", new String[]{"لا", "لأ", "لإ", "لآ"});
        ALTS.put("د", new String[]{"ذ"});
        ALTS.put("ج", new String[]{"چ"});
        ALTS.put("ز", new String[]{"ژ"});
        ALTS.put("ب", new String[]{"پ"});
        ALTS.put("е", new String[]{"ё"});
        ALTS.put("и", new String[]{"й", "і", "ї"});
        ALTS.put("ь", new String[]{"ъ"});
        ALTS.put(".", new String[]{",", "?", "!", "@", "/", ".com"});
    }

    static String[] alternates(String key, boolean upper) {
        if (key == null || key.isEmpty()) return null;
        String[] base = ALTS.get(key.toLowerCase(Locale.ROOT));
        if (base == null) return null;
        if (!upper) return base;
        String[] out = new String[base.length];
        for (int i = 0; i < base.length; i++) out[i] = base[i].toUpperCase(Locale.ROOT);
        return out;
    }

    private static String[][] upperOf(String[][] rows) {
        String[][] out = new String[rows.length][];
        for (int i = 0; i < rows.length; i++) {
            out[i] = new String[rows[i].length];
            for (int j = 0; j < rows[i].length; j++) out[i][j] = rows[i][j].toUpperCase(Locale.ROOT);
        }
        return out;
    }

    static List<Lang> loadGboardLanguages(Context c) {
        ArrayList<Lang> out = new ArrayList<Lang>();
        LinkedHashSet<String> seen = new LinkedHashSet<String>();
        if (c != null) {
            try {
                InputMethodManager imm = (InputMethodManager) c.getSystemService(Context.INPUT_METHOD_SERVICE);
                if (imm != null) {
                    InputMethodInfo gboard = null;
                    for (InputMethodInfo info : imm.getEnabledInputMethodList()) {
                        if (GBOARD_PKG.equals(info.getPackageName())) { gboard = info; break; }
                    }
                    if (gboard == null) {
                        for (InputMethodInfo info : imm.getInputMethodList()) {
                            if (GBOARD_PKG.equals(info.getPackageName())) { gboard = info; break; }
                        }
                    }
                    if (gboard != null) {
                        List<InputMethodSubtype> subs = imm.getEnabledInputMethodSubtypeList(gboard, true);
                        if (subs != null) {
                            for (InputMethodSubtype sub : subs) {
                                if (sub == null || sub.isAuxiliary()) continue;
                                String mode = sub.getMode();
                                if (mode != null && !mode.isEmpty() && !"keyboard".equals(mode)) continue;
                                String tag = subtypeTag(sub);
                                if (tag.isEmpty()) continue;
                                String dedup = tag.toLowerCase(Locale.ROOT);
                                if (!seen.add(dedup)) continue;
                                String layoutHint = "";
                                try { layoutHint = String.valueOf(sub.getExtraValueOf("KeyboardLayoutSet")); } catch (Throwable ignored) { }
                                out.add(forTag(tag, layoutHint));
                            }
                        }
                    }
                }
            } catch (Throwable ignored) { }
        }
        if (out.isEmpty()) {
            try {
                LocaleList list = LocaleList.getDefault();
                for (int i = 0; i < list.size(); i++) {
                    Locale loc = list.get(i);
                    String tag = loc.toLanguageTag();
                    if (seen.add(tag.toLowerCase(Locale.ROOT))) out.add(forTag(tag, ""));
                }
            } catch (Throwable ignored) { }
        }
        if (out.isEmpty()) out.add(forTag("en-US", "qwerty"));
        return out;
    }

    private static String subtypeTag(InputMethodSubtype sub) {
        try {
            String tag = sub.getLanguageTag();
            if (tag != null && !tag.trim().isEmpty()) return tag.trim();
        } catch (Throwable ignored) { }
        String loc = sub.getLocale();
        return loc == null ? "" : loc.trim().replace('_', '-');
    }

    static Lang forTag(String rawTag, String layoutHint) {
        String tag = rawTag == null || rawTag.isEmpty() ? "en-US" : rawTag.replace('_', '-');
        Locale loc = Locale.forLanguageTag(tag);
        String code = loc.getLanguage().toLowerCase(Locale.ROOT);
        String hint = layoutHint == null ? "" : layoutHint.toLowerCase(Locale.ROOT);
        String label = nativeLabel(loc, code);
        String shortLbl = code.length() > 2 ? code.substring(0, 2).toUpperCase(Locale.ROOT) : code.toUpperCase(Locale.ROOT);

        if ("ar".equals(code)) return new Lang(tag, "العربية", "ع", true, false, false, "؟123", "أبج", AR_L, AR_U);
        if ("fa".equals(code)) return new Lang(tag, "فارسی", "فا", true, false, false, "؟123", "ابپ", FA_L, FA_U);
        if ("ur".equals(code)) return new Lang(tag, "اردو", "ار", true, false, false, "؟123", "ابپ", UR_L, UR_U);
        if ("he".equals(code) || "iw".equals(code)) return new Lang(tag, "עברית", "עב", true, false, false, "?123", "אבג", HE_L, HE_L);
        if ("ru".equals(code)) return new Lang(tag, "Русский", "RU", false, true, false, "?123", "АБВ", RU_L, RU_U);
        if ("uk".equals(code)) return new Lang(tag, "Українська", "UK", false, true, false, "?123", "АБВ", UK_L, UK_U);
        if ("el".equals(code)) return new Lang(tag, "Ελληνικά", "EL", false, true, false, "?123", "ΑΒΓ", EL_L, EL_U);
        if ("hi".equals(code)) return new Lang(tag, "हिन्दी", "हि", false, false, false, "?123", "कखग", HI_L, HI_U);
        if ("bn".equals(code)) return new Lang(tag, "বাংলা", "বা", false, false, false, "?123", "কখগ", BN_L, BN_U);
        if ("ko".equals(code)) return new Lang(tag, "한국어", "한", false, false, true, "?123", "한글", KO_L, KO_U);
        if ("ja".equals(code)) return new Lang(tag, "日本語", "あ", false, true, false, "?123", "ABC", EN_L, EN_U);
        if ("zh".equals(code)) return new Lang(tag, "中文", "中", false, true, false, "?123", "ABC", EN_L, EN_U);
        if ("fr".equals(code) || hint.contains("azerty")) return new Lang(tag, label, "FR", false, true, false, "?123", "ABC", FR_L, FR_U);
        if ("de".equals(code) || hint.contains("qwertz")) return new Lang(tag, label, "DE", false, true, false, "?123", "ABC", DE_L, DE_U);
        if ("es".equals(code)) return new Lang(tag, label, "ES", false, true, false, "?123", "ABC", ES_L, ES_U);
        if ("tr".equals(code)) return new Lang(tag, label, "TR", false, true, false, "?123", "ABC", TR_L, TR_U);
        if ("en".equals(code)) return new Lang(tag, "English", "EN", false, true, false, "?123", "ABC", EN_L, EN_U);
        return new Lang(tag, label, shortLbl, false, true, false, "?123", "ABC", EN_L, EN_U);
    }

    private static String nativeLabel(Locale loc, String code) {
        try {
            String s = loc.getDisplayLanguage(loc);
            if (s != null && !s.trim().isEmpty()) {
                return s.substring(0, 1).toUpperCase(loc) + s.substring(1);
            }
        } catch (Throwable ignored) { }
        return code.isEmpty() ? "English" : code.toUpperCase(Locale.ROOT);
    }

    private static final String CHOSEONG = "ㄱㄲㄴㄷㄸㄹㅁㅂㅃㅅㅆㅇㅈㅉㅊㅋㅌㅍㅎ";
    private static final String JUNGSEONG = "ㅏㅐㅑㅒㅓㅔㅕㅖㅗㅘㅙㅚㅛㅜㅝㅞㅟㅠㅡㅢㅣ";
    private static final String JONGSEONG = "\0ㄱㄲㄳㄴㄵㄶㄷㄹㄺㄻㄼㄽㄾㄿㅀㅁㅂㅄㅅㅆㅇㅈㅊㅋㅌㅍㅎ";

    static String[] composeHangul(char prev, char jamo) {
        int choNew = CHOSEONG.indexOf(jamo), jungNew = JUNGSEONG.indexOf(jamo);
        if (choNew < 0 && jungNew < 0) return null;
        int prevCho = CHOSEONG.indexOf(prev);
        if (prevCho >= 0 && jungNew >= 0) {
            char syl = (char) (0xAC00 + (prevCho * 21 + jungNew) * 28);
            return new String[]{"1", String.valueOf(syl)};
        }
        if (prev >= 0xAC00 && prev <= 0xD7A3) {
            int idx = prev - 0xAC00;
            int cho = idx / (21 * 28), jung = (idx / 28) % 21, jong = idx % 28;
            if (jong == 0 && jungNew >= 0) {
                int comb = combineJung(jung, jungNew);
                if (comb >= 0) return new String[]{"1", String.valueOf((char) (0xAC00 + (cho * 21 + comb) * 28))};
            } else if (jong == 0 && choNew >= 0) {
                int j = JONGSEONG.indexOf(jamo);
                if (j > 0) return new String[]{"1", String.valueOf((char) (0xAC00 + (cho * 21 + jung) * 28 + j))};
            } else if (jong > 0 && jungNew >= 0) {
                int[] split = splitJong(jong);
                int nextCho = CHOSEONG.indexOf(JONGSEONG.charAt(split[1]));
                if (nextCho >= 0) {
                    char first = (char) (0xAC00 + (cho * 21 + jung) * 28 + split[0]);
                    char second = (char) (0xAC00 + (nextCho * 21 + jungNew) * 28);
                    return new String[]{"1", "" + first + second};
                }
            } else if (jong > 0 && choNew >= 0) {
                int comb = combineJong(jong, jamo);
                if (comb > 0) return new String[]{"1", String.valueOf((char) (0xAC00 + (cho * 21 + jung) * 28 + comb))};
            }
        }
        return null;
    }

    private static int combineJung(int a, int b) {
        if (a == 8 && b == 0) return 9;
        if (a == 8 && b == 1) return 10;
        if (a == 8 && b == 20) return 11;
        if (a == 13 && b == 4) return 14;
        if (a == 13 && b == 5) return 15;
        if (a == 13 && b == 20) return 16;
        if (a == 18 && b == 20) return 19;
        return -1;
    }

    private static int combineJong(int jong, char c) {
        if (jong == 1 && c == 'ㅅ') return 3;
        if (jong == 4 && c == 'ㅈ') return 5;
        if (jong == 4 && c == 'ㅎ') return 6;
        if (jong == 8 && c == 'ㄱ') return 9;
        if (jong == 8 && c == 'ㅁ') return 10;
        if (jong == 8 && c == 'ㅂ') return 11;
        if (jong == 8 && c == 'ㅅ') return 12;
        if (jong == 8 && c == 'ㅌ') return 13;
        if (jong == 8 && c == 'ㅍ') return 14;
        if (jong == 8 && c == 'ㅎ') return 15;
        if (jong == 17 && c == 'ㅅ') return 18;
        return -1;
    }

    private static int[] splitJong(int jong) {
        switch (jong) {
            case 3: return new int[]{1, 19};
            case 5: return new int[]{4, 22};
            case 6: return new int[]{4, 27};
            case 9: return new int[]{8, 1};
            case 10: return new int[]{8, 16};
            case 11: return new int[]{8, 17};
            case 12: return new int[]{8, 19};
            case 13: return new int[]{8, 25};
            case 14: return new int[]{8, 26};
            case 15: return new int[]{8, 27};
            case 18: return new int[]{17, 19};
            default: return new int[]{0, jong};
        }
    }
}
