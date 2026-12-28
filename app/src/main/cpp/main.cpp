#include "engine.h"
#include <android_native_app_glue.h>
#include <android/log.h>
static void command(android_app* app,int32_t cmd) {
 auto* e=static_cast<aw::Engine*>(app->userData);
 if(cmd==APP_CMD_INIT_WINDOW && app->window) {
  if(!e->attach(app->window)) __android_log_print(ANDROID_LOG_ERROR,"AWRecomp","GLES initialization failed");
 } else if(cmd==APP_CMD_TERM_WINDOW || cmd==APP_CMD_PAUSE) {
  if(cmd==APP_CMD_TERM_WINDOW)e->detach();
 } else if(cmd==APP_CMD_RESUME && app->window && !e->ready()) {
  e->attach(app->window);
 }
}
extern "C" void android_main(android_app* app) {
 app_dummy(); aw::Engine engine; app->userData=&engine; app->onAppCmd=command;
 while(!app->destroyRequested) {
  int events=0; android_poll_source* source=nullptr;
  while(ALooper_pollOnce(engine.ready()?0:-1,nullptr,&events,reinterpret_cast<void**>(&source))>=0) {
   if(source)source->process(app,source);
   if(app->destroyRequested)break;
  }
  if(!app->destroyRequested && engine.ready())engine.tick();
 }
 engine.detach();
}
