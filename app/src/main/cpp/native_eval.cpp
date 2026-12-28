#include <cstdlib>
#include <jni.h>
#include <string>
#include <cmath>

extern "C" JNIEXPORT jint JNICALL
Java_com_example_chessapp_NativeBridge_evalBoard(JNIEnv* env, jclass, jstring fen) {
    const char* s = env->GetStringUTFChars(fen, nullptr);
    if (!s) return 0;
    int score = 0;
    int row = 0, col = 0;
    for (const char* p = s; *p && *p != ' '; ++p) {
        char c = *p;
        if (c == '/') { row++; col = 0; continue; }
        if (c >= '1' && c <= '8') { col += c - '0'; continue; }
        int val = 0;
        switch (c) {
            case 'P': val = 10; break; case 'N': val = 30; break;
            case 'B': val = 30; break; case 'R': val = 50; break;
            case 'Q': val = 90; break; case 'K': val = 0; break;
            case 'p': val = -10; break; case 'n': val = -30; break;
            case 'b': val = -30; break; case 'r': val = -50; break;
            case 'q': val = -90; break; case 'k': val = 0; break;
        }
        int center = 7 - (std::abs(row * 2 - 7) + std::abs(col * 2 - 7)) / 2;
        score += val + (val > 0 ? center : -center);
        col++;
    }
    env->ReleaseStringUTFChars(fen, s);
    return score;
}
