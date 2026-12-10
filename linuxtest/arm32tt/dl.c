#include <stdio.h>
#include <dlfcn.h>
int main(int c, char **v) { void *h = dlopen(v[1], RTLD_NOW); if (!h) { printf("FAIL %s\n", dlerror()); return 1; }
 printf("loaded %s, JNI_OnLoad=%s, initTeamTalkPoll=%s\n", v[1], dlsym(h, "JNI_OnLoad") ? "yes" : "no", dlsym(h, "Java_dk_bearware_TeamTalk5_initTeamTalkPoll") ? "yes" : "no"); return 0; }
