#include <android_native_app_glue.h>
#include <android/log.h>
#include <vulkan/vulkan.h>
#define LOG(...) __android_log_print(ANDROID_LOG_INFO,"AWRecomp",__VA_ARGS__)
static void command(android_app* app,int32_t cmd){if(cmd==APP_CMD_INIT_WINDOW && app->window){uint32_t count=0; VkResult r=vkEnumerateInstanceExtensionProperties(nullptr,&count,nullptr); LOG("Vulkan probe: %d extensions=%u; game engine not implemented",r,count);}}
void android_main(android_app* app){app->onAppCmd=command; while(true){int events=0; android_poll_source* source=nullptr; int id=ALooper_pollOnce(-1,nullptr,&events,(void**)&source); if(id>=0 && source) source->process(app,source); if(app->destroyRequested)return;}}
