#include <stdio.h>
static const int d[11][4];
const void *SL_IID_ANDROIDACOUSTICECHOCANCELLATION=d[0], *SL_IID_ANDROIDAUTOMATICGAINCONTROL=d[1],
    *SL_IID_ANDROIDCONFIGURATION=d[2], *SL_IID_ANDROIDEFFECTCAPABILITIES=d[3], *SL_IID_ANDROIDNOISESUPPRESSION=d[4],
    *SL_IID_ANDROIDSIMPLEBUFFERQUEUE=d[5], *SL_IID_BUFFERQUEUE=d[6], *SL_IID_ENGINE=d[7], *SL_IID_ENVIRONMENTALREVERB=d[8],
    *SL_IID_PLAY=d[9], *SL_IID_RECORD=d[10];
unsigned int slCreateEngine(void **e, unsigned int n, const void *o, unsigned int m, const void *i, const unsigned int *r) {
    fprintf(stderr, "[stub] slCreateEngine called\n"); if (e) *e = 0; return 13; }
