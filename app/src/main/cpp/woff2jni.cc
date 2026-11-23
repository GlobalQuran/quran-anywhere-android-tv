#include <jni.h>
#include <woff2/decode.h>
#include <vector>

// Woff2.decode(bytes): the .woff2 file turned into a .ttf, or null when it is not a valid woff2.
extern "C" JNIEXPORT jbyteArray JNICALL Java_com_globalquran_tv_Woff2_decode(JNIEnv* env, jobject, jbyteArray in) {
    jsize n = env->GetArrayLength(in);
    std::vector<uint8_t> src(n);
    env->GetByteArrayRegion(in, 0, n, reinterpret_cast<jbyte*>(src.data()));
    // the size in the header is only an estimate in some files, so decode into a generous buffer and keep what was written
    size_t cap = woff2::ComputeWOFF2FinalSize(src.data(), src.size());
    cap = cap < 1024 * 1024 ? 1024 * 1024 : (cap > 32u * 1024 * 1024 ? 32u * 1024 * 1024 : cap * 2);
    std::vector<uint8_t> out(cap);
    woff2::WOFF2MemoryOut sink(out.data(), out.size());
    if (!woff2::ConvertWOFF2ToTTF(src.data(), src.size(), &sink)) return nullptr;
    size_t used = sink.Size();
    jbyteArray r = env->NewByteArray(static_cast<jsize>(used));
    env->SetByteArrayRegion(r, 0, static_cast<jsize>(used), reinterpret_cast<const jbyte*>(out.data()));
    return r;
}
