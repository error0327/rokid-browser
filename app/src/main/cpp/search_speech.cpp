#include <jni.h>
#include <whisper.h>

#include <algorithm>
#include <memory>
#include <string>
#include <thread>
#include <vector>

extern "C" JNIEXPORT jbyteArray JNICALL
Java_de_baumann_browser_unit_OfflineVoiceSearch_decode(JNIEnv *env, jclass, jstring model_path,
                                                       jshortArray pcm) {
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

    auto config = whisper_context_default_params();
    config.use_gpu = false;
    const char *path = env->GetStringUTFChars(model_path, nullptr);
    if (!path) return nullptr;
    std::unique_ptr<whisper_context, decltype(&whisper_free)> context(
        whisper_init_from_file_with_params(path, config), &whisper_free);
    env->ReleaseStringUTFChars(model_path, path);
    if (!context) return fail();

    auto params = whisper_full_default_params(WHISPER_SAMPLING_GREEDY);
    params.language = "en";
    params.translate = false;
    params.no_context = true;
    params.no_timestamps = true;
    params.print_progress = params.print_realtime = params.print_timestamps = false;
    params.n_threads = std::clamp(std::thread::hardware_concurrency(), 1u, 4u);
    params.temperature_inc = 0;
    params.greedy.best_of = 1;
    // Each encoder frame spans 20 ms. Keep at least six seconds of context for short phrases.
    params.audio_ctx = std::clamp((length + 319) / 320 + 25, 300, whisper_model_n_audio_ctx(context.get()));
    params.suppress_nst = true;

    if (whisper_full(context.get(), params, audio.data(), length) != 0) return fail();
    std::string transcript;
    for (int i = 0; i < whisper_full_n_segments(context.get()); i++) {
        if (whisper_full_get_segment_no_speech_prob(context.get(), i) < 0.65f) {
            transcript += whisper_full_get_segment_text(context.get(), i);
        }
    }
    auto result = env->NewByteArray(static_cast<jsize>(transcript.size()));
    if (result) env->SetByteArrayRegion(result, 0, static_cast<jsize>(transcript.size()),
                                        reinterpret_cast<const jbyte *>(transcript.data()));
    return result;
}
