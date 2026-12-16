#include <jni.h>
#include <whisper.h>
#ifdef __aarch64__
#include <android/log.h>
#include <ggml-backend.h>
#include <mutex>
#endif

#include <algorithm>
#include <string>
#include <thread>
#include <vector>

extern "C" JNIEXPORT jlong JNICALL
Java_de_baumann_browser_unit_OfflineVoiceSearch_openModel(JNIEnv *env, jclass, jstring model_path,
                                                         jstring library_dir) {
#ifdef __aarch64__
    static std::once_flag load_backends;
    const char *directory = env->GetStringUTFChars(library_dir, nullptr);
    if (!directory) return 0;
    std::call_once(load_backends, [directory] {
        ggml_backend_load_all_from_path(directory);
        __android_log_print(ANDROID_LOG_INFO, "LensSpeech", "%s", whisper_print_system_info());
    });
    env->ReleaseStringUTFChars(library_dir, directory);
    if (!ggml_backend_dev_by_type(GGML_BACKEND_DEVICE_TYPE_CPU)) return 0;
#endif
    auto config = whisper_context_default_params();
    config.use_gpu = false;
    const char *path = env->GetStringUTFChars(model_path, nullptr);
    if (!path) return 0;
    auto *context = whisper_init_from_file_with_params(path, config);
    env->ReleaseStringUTFChars(model_path, path);
    return reinterpret_cast<jlong>(context);
}

extern "C" JNIEXPORT void JNICALL
Java_de_baumann_browser_unit_OfflineVoiceSearch_closeModel(JNIEnv *, jclass, jlong handle) {
    whisper_free(reinterpret_cast<whisper_context *>(handle));
}

extern "C" JNIEXPORT jbyteArray JNICALL
Java_de_baumann_browser_unit_OfflineVoiceSearch_decode(JNIEnv *env, jclass, jlong handle, jshortArray pcm) {
    const auto fail = [env]() -> jbyteArray {
        env->ThrowNew(env->FindClass("java/lang/IllegalStateException"), "Voice recognition failed");
        return nullptr;
    };
    const int length = env->GetArrayLength(pcm);
    if (length <= 0 || length > WHISPER_CHUNK_SIZE * WHISPER_SAMPLE_RATE) return fail();
    std::vector<jshort> samples(length);
    env->GetShortArrayRegion(pcm, 0, length, samples.data());
    if (env->ExceptionCheck()) return nullptr;
    std::vector<float> audio(length);
    std::transform(samples.begin(), samples.end(), audio.begin(), [](jshort sample) {
        return sample / 32768.0f;
    });
    std::fill(samples.begin(), samples.end(), 0);

    auto *context = reinterpret_cast<whisper_context *>(handle);
    auto params = whisper_full_default_params(WHISPER_SAMPLING_GREEDY);
    params.language = "en";
    params.translate = false;
    params.no_context = true;
    params.no_timestamps = true;
    params.single_segment = true;
    params.print_progress = params.print_realtime = params.print_timestamps = false;
    params.n_threads = std::clamp(std::thread::hardware_concurrency(), 1u, 4u);
    params.temperature_inc = 0;
    params.greedy.best_of = 1;
    // Each encoder frame spans 20 ms. Give short utterances room to finish the final word.
    params.audio_ctx = std::clamp((length + 319) / 320 + 45, 160, whisper_model_n_audio_ctx(context));
    // Bound decoder loops by how much speech we actually recorded.
    params.max_tokens = std::clamp((length * 8 + WHISPER_SAMPLE_RATE - 1) / WHISPER_SAMPLE_RATE + 8, 16, 192);
    params.suppress_nst = true;

    if (whisper_full(context, params, audio.data(), length) != 0) return fail();
    std::string transcript;
    for (int i = 0; i < whisper_full_n_segments(context); i++) {
        if (whisper_full_get_segment_no_speech_prob(context, i) < 0.65f) {
            transcript += whisper_full_get_segment_text(context, i);
        }
    }
    auto result = env->NewByteArray(static_cast<jsize>(transcript.size()));
    if (result) env->SetByteArrayRegion(result, 0, static_cast<jsize>(transcript.size()),
                                        reinterpret_cast<const jbyte *>(transcript.data()));
    return result;
}
