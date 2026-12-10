/*
 * Parekoy 1.9: a stand-in for libvidstab.so (video stabilization), which the bot never uses.
 *
 * Why: the youtubedl-android ffmpeg package ships libvidstab.so and libsoxr.so, and each one has
 * its own private copy of the OpenMP runtime built in, with the same exported names. libsoxr (the
 * resampler the bot uses) has two clean-up functions that run when ffmpeg exits and call
 * omp_destroy_lock() on locks that OpenMP's own clean-up has already thrown away. libvidstab is
 * loaded first, so the linker sends those calls to libvidstab's copy, which never set anything up:
 * ffmpeg crashes with SIGSEGV at address 0x8 in libvidstab, called from libsoxr, under exit()
 * (seen on a Samsung A04s, Android 14). Taking libvidstab's runtime away alone is not enough:
 * soxr's own copy crashes in the same place, because its tables are already gone by then.
 *
 * So this stand-in, which loads where libvidstab did, has no OpenMP runtime and answers just
 * omp_destroy_lock / omp_destroy_nest_lock with "nothing to do". In libsoxr those are only called
 * from the two exit-time clean-ups (10 calls, checked with objdump), so nothing else changes:
 * locks are still made, taken and released by soxr's own runtime while the song plays.
 *
 * libavfilter only needs these names to exist. Every function says "error" (VS_ERROR = -1),
 * so the vidstabdetect / vidstabtransform filters fail to start instead of doing anything.
 * No libc: nothing here calls anything.
 */
#define EXPORT __attribute__((visibility("default")))

EXPORT int VS_ERROR = -1;
EXPORT int VS_OK = 0;
EXPORT int VS_ERROR_TYPE = 0;
EXPORT int VS_WARN_TYPE = 1;
EXPORT int VS_INFO_TYPE = 2;
EXPORT int VS_MSG_TYPE = 3;

static void *no_alloc(unsigned long n) { (void)n; return 0; }
static void *no_realloc(void *p, unsigned long n) { (void)p; (void)n; return 0; }
static void no_free(void *p) { (void)p; }
static int no_log(int type, const char *tag, const char *fmt, ...) { (void)type; (void)tag; (void)fmt; return -1; }

/* libavfilter sets these to av_malloc / av_free / its logger */
EXPORT void *(*vs_malloc)(unsigned long) = no_alloc;
EXPORT void *(*vs_realloc)(void *, unsigned long) = no_realloc;
EXPORT void (*vs_free)(void *) = no_free;
EXPORT void *(*vs_zalloc)(unsigned long) = no_alloc;
EXPORT int (*vs_log)(int, const char *, const char *, ...) = no_log;

/* same layout as vid.stab's Transform and VSVector, so the by-value returns match the ABI */
typedef struct { double x, y, alpha, zoom, barrel, rshutter; int extra; } Transform;
typedef struct { void **data; int buffersize; int nelems; } VSVector;

/* see above: exit-time lock clean-up is skipped, the process is ending anyway */
EXPORT void omp_destroy_lock(void *lock) { (void)lock; }
EXPORT void omp_destroy_nest_lock(void *lock) { (void)lock; }

#define FAIL_INT(name) EXPORT int name() { return -1; }
#define NOTHING(name) EXPORT void name() { }

FAIL_INT(vsFrameInfoInit)
FAIL_INT(vsMotionDetectInit)
FAIL_INT(vsMotionDetection)
FAIL_INT(vsPrepareFile)
FAIL_INT(vsWriteToFile)
FAIL_INT(vsReadOldTransforms)
FAIL_INT(vsLocalmotions2Transforms)
FAIL_INT(vsPreprocessTransforms)
FAIL_INT(vsTransformDataInit)
FAIL_INT(vsTransformPrepare)
FAIL_INT(vsDoTransform)
FAIL_INT(vsTransformFinish)
FAIL_INT(vs_vector_del)
NOTHING(vsMotionDetectGetConfig)
NOTHING(vsMotionDetectionCleanup)
NOTHING(vsTransformGetConfig)
NOTHING(vsTransformDataCleanup)
NOTHING(vsTransformationsCleanup)

/* vf_vidstabtransform prints the interpolation name in its log */
EXPORT const char *getInterpolationTypeName(int type) { (void)type; return "none"; }

EXPORT const void *vsTransformGetSrcFrameInfo(const void *td) { (void)td; return 0; }
EXPORT const void *vsTransformGetDestFrameInfo(const void *td) { (void)td; return 0; }

EXPORT Transform vsGetNextTransform(const void *td, void *trans) {
    (void)td; (void)trans;
    Transform t;
    t.x = 0; t.y = 0; t.alpha = 0; t.zoom = 0; t.barrel = 0; t.rshutter = 0; t.extra = 0;
    return t;
}

EXPORT VSVector vsReadLocalMotionsFile(void *f) {
    (void)f;
    VSVector v;
    v.data = 0; v.buffersize = 0; v.nelems = 0;
    return v;
}
