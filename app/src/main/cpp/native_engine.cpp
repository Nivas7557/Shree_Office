#include <jni.h>
#include <string>
#include <algorithm>
#include <cctype>

extern "C" {

JNIEXPORT jintArray JNICALL
Java_shree_office_NativeEngine_analyzeText(JNIEnv *env, jobject, jstring jText) {
    const char *raw = env->GetStringUTFChars(jText, nullptr);
    int chars = 0;
    int words = 0;
    int lines = 1;
    bool inWord = false;

    for (const char *p = raw; *p != '\0'; ++p) {
        unsigned char c = static_cast<unsigned char>(*p);
        if ((c & 0xC0) != 0x80) { // Count UTF-8 codepoints accurately
            chars++;
        }
        if (c == '\n') {
            lines++;
        }
        if (std::isspace(c)) {
            inWord = false;
        } else if (!inWord) {
            inWord = true;
            words++;
        }
    }
    env->ReleaseStringUTFChars(jText, raw);

    jint result[3] = {words, chars, lines};
    jintArray out = env->NewIntArray(3);
    env->SetIntArrayRegion(out, 0, 3, result);
    return out;
}

JNIEXPORT jstring JNICALL
Java_shree_office_NativeEngine_transformCase(JNIEnv *env, jobject, jstring jText, jint mode) {
    const char *raw = env->GetStringUTFChars(jText, nullptr);
    std::string str(raw);
    env->ReleaseStringUTFChars(jText, raw);

    if (mode == 1) { // UPPERCASE
        std::transform(str.begin(), str.end(), str.begin(), [](unsigned char c) { return std::toupper(c); });
    } else if (mode == 2) { // lowercase
        std::transform(str.begin(), str.end(), str.begin(), [](unsigned char c) { return std::tolower(c); });
    } else if (mode == 3) { // Title Case
        bool capNext = true;
        for (size_t i = 0; i < str.size(); ++i) {
            unsigned char c = static_cast<unsigned char>(str[i]);
            if (std::isspace(c)) {
                capNext = true;
            } else if (capNext) {
                str[i] = std::toupper(c);
                capNext = false;
            } else {
                str[i] = std::tolower(c);
            }
        }
    }
    return env->NewStringUTF(str.c_str());
}

JNIEXPORT jstring JNICALL
Java_shree_office_NativeEngine_fastReplaceAll(JNIEnv *env, jobject, jstring jText, jstring jFind, jstring jRep) {
    const char *rawText = env->GetStringUTFChars(jText, nullptr);
    const char *rawFind = env->GetStringUTFChars(jFind, nullptr);
    const char *rawRep = env->GetStringUTFChars(jRep, nullptr);

    std::string text(rawText);
    std::string findStr(rawFind);
    std::string repStr(rawRep);

    env->ReleaseStringUTFChars(jText, rawText);
    env->ReleaseStringUTFChars(jFind, rawFind);
    env->ReleaseStringUTFChars(jRep, rawRep);

    if (!findStr.empty()) {
        size_t pos = 0;
        while ((pos = text.find(findStr, pos)) != std::string::npos) {
            text.replace(pos, findStr.length(), repStr);
            pos += repStr.length();
        }
    }
    return env->NewStringUTF(text.c_str());
}

}

