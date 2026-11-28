#include <jni.h>
#include <signal.h>
#include <setjmp.h>
#include <string.h>
#include <unistd.h>

static __thread sigjmp_buf g_jmp;
static __thread volatile sig_atomic_t g_has_jmp = 0;
static volatile sig_atomic_t g_last_signal = 0;
static volatile sig_atomic_t g_recovery_enabled = 1;
static char g_alt_stack[64 * 1024];

static void crash_handler(int sig, siginfo_t *info, void *context) {
    g_last_signal = sig;
    if (g_recovery_enabled && g_has_jmp) {
        g_has_jmp = 0;
        siglongjmp(g_jmp, 1);
    }
    struct sigaction sa;
    memset(&sa, 0, sizeof(sa));
    sa.sa_handler = SIG_DFL;
    sigemptyset(&sa.sa_mask);
    sigaction(sig, &sa, NULL);
    raise(sig);
}

JNIEXPORT jboolean JNICALL
Java_com_lspguard_core_NativeGuard_installNative(JNIEnv *env, jclass clazz) {
    stack_t ss;
    ss.ss_sp = g_alt_stack;
    ss.ss_size = sizeof(g_alt_stack);
    ss.ss_flags = 0;
    sigaltstack(&ss, NULL);

    struct sigaction sa;
    memset(&sa, 0, sizeof(sa));
    sa.sa_sigaction = crash_handler;
    sa.sa_flags = SA_SIGINFO | SA_ONSTACK;
    sigemptyset(&sa.sa_mask);
    int signals[] = {SIGSEGV, SIGABRT, SIGBUS, SIGILL, SIGFPE};
    for (int i = 0; i < 5; i++) {
        sigaction(signals[i], &sa, NULL);
    }
    return JNI_TRUE;
}

JNIEXPORT jint JNICALL
Java_com_lspguard_core_NativeGuard_runProtected(JNIEnv *env, jclass clazz, jobject runnable) {
    g_has_jmp = 1;
    int result = sigsetjmp(g_jmp, 1);
    if (result == 0) {
        jclass runnableClass = (*env)->GetObjectClass(env, runnable);
        jmethodID runMethod = (*env)->GetMethodID(env, runnableClass, "run", "()V");
        if (runMethod != NULL) {
            (*env)->CallVoidMethod(env, runnable, runMethod);
        }
        g_has_jmp = 0;
        return 0;
    }
    g_has_jmp = 0;
    return result;
}

JNIEXPORT jint JNICALL
Java_com_lspguard_core_NativeGuard_lastSignal(JNIEnv *env, jclass clazz) {
    return g_last_signal;
}

JNIEXPORT void JNICALL
Java_com_lspguard_core_NativeGuard_setRecoveryEnabled(JNIEnv *env, jclass clazz,
                                                       jboolean enabled) {
    g_recovery_enabled = enabled ? 1 : 0;
}

JNIEXPORT void JNICALL
Java_com_lspguard_core_NativeGuard_crashForTest(JNIEnv *env, jclass clazz) {
    raise(SIGSEGV);
}
