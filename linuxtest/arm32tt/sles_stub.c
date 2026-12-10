/* Stand-in for Android's libOpenSLES.so so TeamTalk loads under qemu: an engine that exists but
 * has no sound devices (every create call fails), like a phone without OpenSL audio. */
#include <stdio.h>
#include <string.h>
typedef unsigned int R;
static const int d[12][4];
const void *SL_IID_ANDROIDACOUSTICECHOCANCELLATION=d[0], *SL_IID_ANDROIDAUTOMATICGAINCONTROL=d[1],
    *SL_IID_ANDROIDCONFIGURATION=d[2], *SL_IID_ANDROIDEFFECTCAPABILITIES=d[3], *SL_IID_ANDROIDNOISESUPPRESSION=d[4],
    *SL_IID_ANDROIDSIMPLEBUFFERQUEUE=d[5], *SL_IID_BUFFERQUEUE=d[6], *SL_IID_ENGINE=d[7], *SL_IID_ENVIRONMENTALREVERB=d[8],
    *SL_IID_PLAY=d[9], *SL_IID_RECORD=d[10], *SL_IID_AUDIOIODEVICECAPABILITIES=d[11];
static R fail() { return 13; }
static void *engfn[64];
static void **engitf = engfn;
static R realize(void *s, unsigned b) { return 0; }
static R resume(void *s, unsigned b) { return 0; }
static R getstate(void *s, unsigned *st) { if (st) *st = 2; return 0; }
static R getitf(void *s, const void *iid, void *out) {
    if (iid == SL_IID_ENGINE) { *(void***)out = (void**)&engitf; return 0; }
    *(void**)out = 0; return 12; }
static void destroy(void *s) { }
static void *objfn[16] = { realize, resume, getstate, getitf, fail, fail, destroy, fail, fail, fail, fail, fail, fail, fail, fail, fail };
static void **objitf = objfn;
R slCreateEngine(void ***e, R n, const void *o, R m, const void *i, const R *r) {
    for (int k = 0; k < 64; k++) engfn[k] = (void*)fail;
    *e = (void**)&objitf; return 0; }
