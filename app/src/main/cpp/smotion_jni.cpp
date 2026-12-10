#include <jni.h>
#include <string>
#include <mutex>
#include "smotion_gguf_engine.h"

namespace {
std::mutex g_engineMutex;
smotion::SmotionGgufEngine g_engine;
std::string g_lastError;
}

extern "C" {

JNIEXPORT jboolean JNICALL
Java_com_sarim_smotion_ai_SmotionNativeLlmEngine_nativeLoadModel(
    JNIEnv* env,
    jobject /*thiz*/,
    jstring jPath,
    jint maxCtxLen,
    jint numThreads
) {
    const char* cPath = env->GetStringUTFChars(jPath, nullptr);
    if (!cPath) return JNI_FALSE;
    std::string path(cPath);
    env->ReleaseStringUTFChars(jPath, cPath);

    std::lock_guard<std::mutex> lock(g_engineMutex);
    g_lastError.clear();
    const bool ok = g_engine.loadModel(path, static_cast<int>(maxCtxLen), static_cast<int>(numThreads), g_lastError);
    return ok ? JNI_TRUE : JNI_FALSE;
}

JNIEXPORT jstring JNICALL
Java_com_sarim_smotion_ai_SmotionNativeLlmEngine_nativeGenerateJson(
    JNIEnv* env,
    jobject /*thiz*/,
    jstring jSystemPrompt,
    jstring jUserPrompt,
    jint maxNewTokens,
    jfloat temperature
) {
    const char* cSys = env->GetStringUTFChars(jSystemPrompt, nullptr);
    const char* cUsr = env->GetStringUTFChars(jUserPrompt, nullptr);
    std::string sys = cSys ? cSys : "";
    std::string usr = cUsr ? cUsr : "";
    if (cSys) env->ReleaseStringUTFChars(jSystemPrompt, cSys);
    if (cUsr) env->ReleaseStringUTFChars(jUserPrompt, cUsr);

    std::lock_guard<std::mutex> lock(g_engineMutex);
    const std::string out = g_engine.generateJson(sys, usr, static_cast<int>(maxNewTokens), static_cast<float>(temperature));
    return env->NewStringUTF(out.c_str());
}

JNIEXPORT jstring JNICALL
Java_com_sarim_smotion_ai_SmotionNativeLlmEngine_nativeGetSummary(JNIEnv* env, jobject /*thiz*/) {
    std::lock_guard<std::mutex> lock(g_engineMutex);
    return env->NewStringUTF(g_engine.getSummary().c_str());
}

JNIEXPORT jstring JNICALL
Java_com_sarim_smotion_ai_SmotionNativeLlmEngine_nativeGetLastError(JNIEnv* env, jobject /*thiz*/) {
    std::lock_guard<std::mutex> lock(g_engineMutex);
    return env->NewStringUTF(g_lastError.c_str());
}

JNIEXPORT void JNICALL
Java_com_sarim_smotion_ai_SmotionNativeLlmEngine_nativeUnload(JNIEnv* /*env*/, jobject /*thiz*/) {
    std::lock_guard<std::mutex> lock(g_engineMutex);
    g_engine.unload();
}

} // extern "C"
