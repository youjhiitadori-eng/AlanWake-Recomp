#include <jni.h>
#include <android/native_window.h>
#include <android/native_window_jni.h>
#define VK_USE_PLATFORM_ANDROID_KHR 1
#include <vulkan/vulkan.h>
#include <dlfcn.h>
#include <string>
#include <vector>
#include <cstring>
#include <algorithm>

// Caller owns the window and must destroy the returned surface before its instance.
static VkResult createWakeAndroidSurface(VkInstance instance, ANativeWindow* window,
        PFN_vkCreateAndroidSurfaceKHR createSurface, VkSurfaceKHR* out) {
 if (!out) return VK_ERROR_INITIALIZATION_FAILED;
 *out = VK_NULL_HANDLE;
 if (!instance || !window || !createSurface) return VK_ERROR_INITIALIZATION_FAILED;
 VkAndroidSurfaceCreateInfoKHR info{};
 info.sType = VK_STRUCTURE_TYPE_ANDROID_SURFACE_CREATE_INFO_KHR;
 info.window = window;
 VkResult rc = createSurface(instance, &info, nullptr, out);
 if (rc != VK_SUCCESS) *out = VK_NULL_HANDLE;
 return rc;
}

extern "C" JNIEXPORT jstring JNICALL
Java_com_wakedroid_launcher_NativeBridge_vulkanProbe(JNIEnv* env,jclass){
 std::string result="Vulkan probe: ";
 void* lib=dlopen("libvulkan.so",RTLD_NOW|RTLD_LOCAL);
 if(!lib)return env->NewStringUTF("Vulkan probe: Android loader unavailable");
 auto gpa=reinterpret_cast<PFN_vkGetInstanceProcAddr>(dlsym(lib,"vkGetInstanceProcAddr"));
 if(!gpa){dlclose(lib);return env->NewStringUTF("Vulkan probe: vkGetInstanceProcAddr unavailable");}
 auto enumerate=reinterpret_cast<PFN_vkEnumerateInstanceExtensionProperties>(gpa(VK_NULL_HANDLE,"vkEnumerateInstanceExtensionProperties"));
 auto create=reinterpret_cast<PFN_vkCreateInstance>(gpa(VK_NULL_HANDLE,"vkCreateInstance"));
 if(!enumerate||!create){dlclose(lib);return env->NewStringUTF("Vulkan probe: global functions unavailable");}
 uint32_t n=0;VkResult rc=enumerate(nullptr,&n,nullptr);
 if(rc!=VK_SUCCESS||n>1024){dlclose(lib);return env->NewStringUTF("Vulkan probe: extension query failed");}
 std::vector<VkExtensionProperties> ext(n);rc=enumerate(nullptr,&n,ext.data());
 if(rc!=VK_SUCCESS&&rc!=VK_INCOMPLETE){dlclose(lib);return env->NewStringUTF("Vulkan probe: extension enumeration failed");}
 bool surface=false,androidSurface=false;
 for(uint32_t i=0;i<n&&i<ext.size();i++){
  surface|=strcmp(ext[i].extensionName,VK_KHR_SURFACE_EXTENSION_NAME)==0;
  androidSurface|=strcmp(ext[i].extensionName,VK_KHR_ANDROID_SURFACE_EXTENSION_NAME)==0;
 }
 if(!surface||!androidSurface){dlclose(lib);return env->NewStringUTF("Vulkan probe: Android surface extensions missing");}
 const char* names[]={VK_KHR_SURFACE_EXTENSION_NAME,VK_KHR_ANDROID_SURFACE_EXTENSION_NAME};
 VkApplicationInfo app{};app.sType=VK_STRUCTURE_TYPE_APPLICATION_INFO;app.pApplicationName="WakeDroid probe";app.apiVersion=VK_API_VERSION_1_0;
 VkInstanceCreateInfo ci{};ci.sType=VK_STRUCTURE_TYPE_INSTANCE_CREATE_INFO;ci.pApplicationInfo=&app;ci.enabledExtensionCount=2;ci.ppEnabledExtensionNames=names;
 VkInstance instance=VK_NULL_HANDLE;rc=create(&ci,nullptr,&instance);
 if(rc!=VK_SUCCESS){result+="instance creation failed ("+std::to_string(rc)+")";dlclose(lib);return env->NewStringUTF(result.c_str());}
 auto destroy=reinterpret_cast<PFN_vkDestroyInstance>(gpa(instance,"vkDestroyInstance"));
 if(!destroy)destroy=reinterpret_cast<PFN_vkDestroyInstance>(dlsym(lib,"vkDestroyInstance"));
 if(!destroy){dlclose(lib);return env->NewStringUTF("Vulkan probe: destroy function missing; instance cleanup unavailable");}
 auto createAndroidSurface=reinterpret_cast<PFN_vkCreateAndroidSurfaceKHR>(gpa(instance,"vkCreateAndroidSurfaceKHR"));
 auto destroySurface=reinterpret_cast<PFN_vkDestroySurfaceKHR>(gpa(instance,"vkDestroySurfaceKHR"));
 result+=(createAndroidSurface&&destroySurface)?"; Android surface creation entry points available":"; Android surface creation entry points incomplete";
 auto surfaceSupport=reinterpret_cast<PFN_vkGetPhysicalDeviceSurfaceSupportKHR>(gpa(instance,"vkGetPhysicalDeviceSurfaceSupportKHR"));
 auto surfaceCaps=reinterpret_cast<PFN_vkGetPhysicalDeviceSurfaceCapabilitiesKHR>(gpa(instance,"vkGetPhysicalDeviceSurfaceCapabilitiesKHR"));
 auto surfaceFormats=reinterpret_cast<PFN_vkGetPhysicalDeviceSurfaceFormatsKHR>(gpa(instance,"vkGetPhysicalDeviceSurfaceFormatsKHR"));
 auto presentModes=reinterpret_cast<PFN_vkGetPhysicalDeviceSurfacePresentModesKHR>(gpa(instance,"vkGetPhysicalDeviceSurfacePresentModesKHR"));
 result+=(surfaceSupport&&surfaceCaps&&surfaceFormats&&presentModes)?"; surface capability entry points available; actual surface not tested":"; surface capability entry points incomplete";
 auto devices=reinterpret_cast<PFN_vkEnumeratePhysicalDevices>(gpa(instance,"vkEnumeratePhysicalDevices"));
 auto props=reinterpret_cast<PFN_vkGetPhysicalDeviceProperties>(gpa(instance,"vkGetPhysicalDeviceProperties"));
 auto deviceExt=reinterpret_cast<PFN_vkEnumerateDeviceExtensionProperties>(gpa(instance,"vkEnumerateDeviceExtensionProperties"));
 auto queues=reinterpret_cast<PFN_vkGetPhysicalDeviceQueueFamilyProperties>(gpa(instance,"vkGetPhysicalDeviceQueueFamilyProperties"));
 uint32_t count=0;rc=devices?devices(instance,&count,nullptr):VK_ERROR_INITIALIZATION_FAILED;
 if(rc==VK_SUCCESS&&count>0&&count<256&&props){
  std::vector<VkPhysicalDevice> list(count);rc=devices(instance,&count,list.data());
  if((rc==VK_SUCCESS||rc==VK_INCOMPLETE)&&count>0){VkPhysicalDeviceProperties p{};props(list[0],&p);result+="; Android loader OK; GPU "+std::string(p.deviceName)+"; API "+std::to_string(VK_VERSION_MAJOR(p.apiVersion))+"."+std::to_string(VK_VERSION_MINOR(p.apiVersion))+"."+std::to_string(VK_VERSION_PATCH(p.apiVersion))+"; presentation not tested";}
  else result+="physical device enumeration failed";
 }else result+="; no usable physical device";
 if(queues&&devices){uint32_t dc=0;if(devices(instance,&dc,nullptr)==VK_SUCCESS&&dc>0&&dc<256){std::vector<VkPhysicalDevice> ds(dc);if(devices(instance,&dc,ds.data())==VK_SUCCESS&&dc){if(deviceExt){uint32_t ec=0;VkResult er=deviceExt(ds[0],nullptr,&ec,nullptr);if(er==VK_SUCCESS&&ec>0&&ec<4096){std::vector<VkExtensionProperties> ep(ec);er=deviceExt(ds[0],nullptr,&ec,ep.data());if(er==VK_SUCCESS||er==VK_INCOMPLETE){bool swap=false;for(uint32_t i=0;i<ec&&i<ep.size();++i)swap|=strcmp(ep[i].extensionName,VK_KHR_SWAPCHAIN_EXTENSION_NAME)==0;result+=swap?"; swapchain extension available":"; swapchain extension unavailable";}else result+="; device extension query failed";}else result+="; device extension count invalid or unavailable";}else result+="; device extension function unavailable";uint32_t qc=0;queues(ds[0],&qc,nullptr);if(qc>0&&qc<1024){std::vector<VkQueueFamilyProperties> q(qc);queues(ds[0],&qc,q.data());bool graphics=false;for(uint32_t i=0;i<qc&&i<q.size();++i){if(!q[i].queueCount)continue;graphics|=(q[i].queueFlags&VK_QUEUE_GRAPHICS_BIT)!=0;}result+=graphics?"; graphics queue available":"; graphics queue unavailable";result+="; presentation support requires a real Android surface";}}}}
 destroy(instance,nullptr);dlclose(lib);return env->NewStringUTF(result.c_str());
}

 // Diagnostic only: create a temporary surface, query real device capabilities, then release it.
extern "C" JNIEXPORT jstring JNICALL
Java_com_wakedroid_launcher_NativeBridge_vulkanSurfaceProbe(JNIEnv* env,jclass,jobject javaSurface) {
 if(!javaSurface)return env->NewStringUTF("Vulkan surface: null");
 ANativeWindow* window=ANativeWindow_fromSurface(env,javaSurface);
 if(!window)return env->NewStringUTF("Vulkan surface: native window unavailable");
 void* lib=dlopen("libvulkan.so",RTLD_NOW|RTLD_LOCAL);
 if(!lib){ANativeWindow_release(window);return env->NewStringUTF("Vulkan surface: loader unavailable");}
 auto gpa=reinterpret_cast<PFN_vkGetInstanceProcAddr>(dlsym(lib,"vkGetInstanceProcAddr"));
 auto create=gpa?reinterpret_cast<PFN_vkCreateInstance>(gpa(VK_NULL_HANDLE,"vkCreateInstance")):nullptr;
 const char* extensions[]={VK_KHR_SURFACE_EXTENSION_NAME,VK_KHR_ANDROID_SURFACE_EXTENSION_NAME};
 VkInstanceCreateInfo ci{};ci.sType=VK_STRUCTURE_TYPE_INSTANCE_CREATE_INFO;
 ci.enabledExtensionCount=2;ci.ppEnabledExtensionNames=extensions;
 VkInstance instance=VK_NULL_HANDLE;VkSurfaceKHR surface=VK_NULL_HANDLE;
 std::string result="Vulkan surface: ";
 VkResult rc=create?create(&ci,nullptr,&instance):VK_ERROR_INITIALIZATION_FAILED;
 if(rc!=VK_SUCCESS)result+="instance failed ("+std::to_string(rc)+")";
 else {
  auto destroy=reinterpret_cast<PFN_vkDestroyInstance>(gpa(instance,"vkDestroyInstance"));
  if(!destroy)destroy=reinterpret_cast<PFN_vkDestroyInstance>(dlsym(lib,"vkDestroyInstance"));
  auto cs=reinterpret_cast<PFN_vkCreateAndroidSurfaceKHR>(gpa(instance,"vkCreateAndroidSurfaceKHR"));
  auto ds=reinterpret_cast<PFN_vkDestroySurfaceKHR>(gpa(instance,"vkDestroySurfaceKHR"));
  auto devices=reinterpret_cast<PFN_vkEnumeratePhysicalDevices>(gpa(instance,"vkEnumeratePhysicalDevices"));
  auto queues=reinterpret_cast<PFN_vkGetPhysicalDeviceQueueFamilyProperties>(gpa(instance,"vkGetPhysicalDeviceQueueFamilyProperties"));
  auto support=reinterpret_cast<PFN_vkGetPhysicalDeviceSurfaceSupportKHR>(gpa(instance,"vkGetPhysicalDeviceSurfaceSupportKHR"));
  auto caps=reinterpret_cast<PFN_vkGetPhysicalDeviceSurfaceCapabilitiesKHR>(gpa(instance,"vkGetPhysicalDeviceSurfaceCapabilitiesKHR"));
  if(!destroy||!cs||!ds||!devices||!queues||!support||!caps)result+="required entry points missing";
  else {
   rc=createWakeAndroidSurface(instance,window,cs,&surface);
   if(rc!=VK_SUCCESS)result+="creation failed ("+std::to_string(rc)+")";
   else {
    result+="created; ";
    uint32_t n=0;rc=devices(instance,&n,nullptr);bool found=false;
    if(rc==VK_SUCCESS&&n>0&&n<256){
     std::vector<VkPhysicalDevice> list(n);rc=devices(instance,&n,list.data());
     if(rc==VK_SUCCESS||rc==VK_INCOMPLETE)for(uint32_t i=0;i<n&&i<list.size()&&!found;++i){
      VkSurfaceCapabilitiesKHR sc{};if(caps(list[i],surface,&sc)!=VK_SUCCESS)continue;
      uint32_t qn=0;queues(list[i],&qn,nullptr);if(!qn||qn>1024)continue;
      std::vector<VkQueueFamilyProperties> q(qn);queues(list[i],&qn,q.data());
      for(uint32_t j=0;j<qn&&j<q.size();++j){
       VkBool32 present=VK_FALSE;
       if(q[j].queueCount&&(q[j].queueFlags&VK_QUEUE_GRAPHICS_BIT)&&support(list[i],j,surface,&present)==VK_SUCCESS&&present){
        result+="graphics/present queue "+std::to_string(j)+"; ";
        auto ext=reinterpret_cast<PFN_vkEnumerateDeviceExtensionProperties>(gpa(instance,"vkEnumerateDeviceExtensionProperties"));
        auto formats=reinterpret_cast<PFN_vkGetPhysicalDeviceSurfaceFormatsKHR>(gpa(instance,"vkGetPhysicalDeviceSurfaceFormatsKHR"));
        auto modes=reinterpret_cast<PFN_vkGetPhysicalDeviceSurfacePresentModesKHR>(gpa(instance,"vkGetPhysicalDeviceSurfacePresentModesKHR"));
        auto cd=reinterpret_cast<PFN_vkCreateDevice>(gpa(instance,"vkCreateDevice"));
        uint32_t en=0,fn=0,mn=0;bool hasSwap=false;
        if(ext&&formats&&modes&&cd&&ext(list[i],nullptr,&en,nullptr)==VK_SUCCESS&&en&&en<4096){
         std::vector<VkExtensionProperties> ep(en);VkResult er=ext(list[i],nullptr,&en,ep.data());
         if(er==VK_SUCCESS||er==VK_INCOMPLETE)for(uint32_t k=0;k<en&&k<ep.size();++k)hasSwap|=strcmp(ep[k].extensionName,VK_KHR_SWAPCHAIN_EXTENSION_NAME)==0;
        }
        if(!hasSwap||!formats||!modes||!cd||formats(list[i],surface,&fn,nullptr)!=VK_SUCCESS||!fn||fn>1024||modes(list[i],surface,&mn,nullptr)!=VK_SUCCESS||!mn||mn>1024)result+="swapchain prerequisites unavailable";
        else {
         std::vector<VkSurfaceFormatKHR> fs(fn);std::vector<VkPresentModeKHR> ms(mn);
         VkResult fr=formats(list[i],surface,&fn,fs.data()),mr=modes(list[i],surface,&mn,ms.data());
         if((fr!=VK_SUCCESS&&fr!=VK_INCOMPLETE)||(mr!=VK_SUCCESS&&mr!=VK_INCOMPLETE)||!fn||!mn||!(sc.supportedUsageFlags&VK_IMAGE_USAGE_COLOR_ATTACHMENT_BIT))result+="surface format/mode/usage unavailable";
         else {
          float priority=1.f;VkDeviceQueueCreateInfo qi{};qi.sType=VK_STRUCTURE_TYPE_DEVICE_QUEUE_CREATE_INFO;qi.queueFamilyIndex=j;qi.queueCount=1;qi.pQueuePriorities=&priority;
          const char* de[]={VK_KHR_SWAPCHAIN_EXTENSION_NAME};VkDeviceCreateInfo di{};di.sType=VK_STRUCTURE_TYPE_DEVICE_CREATE_INFO;di.queueCreateInfoCount=1;di.pQueueCreateInfos=&qi;di.enabledExtensionCount=1;di.ppEnabledExtensionNames=de;
          VkDevice device=VK_NULL_HANDLE;VkResult dr=cd(list[i],&di,nullptr,&device);
          if(dr!=VK_SUCCESS)result+="device failed ("+std::to_string(dr)+")";
          else {
           auto gdpa=reinterpret_cast<PFN_vkGetDeviceProcAddr>(gpa(instance,"vkGetDeviceProcAddr"));
           auto dd=gdpa?reinterpret_cast<PFN_vkDestroyDevice>(gdpa(device,"vkDestroyDevice")):nullptr;
           if(!dd)dd=reinterpret_cast<PFN_vkDestroyDevice>(gpa(instance,"vkDestroyDevice"));
           if(!dd)dd=reinterpret_cast<PFN_vkDestroyDevice>(dlsym(lib,"vkDestroyDevice"));
           auto cswap=gdpa?reinterpret_cast<PFN_vkCreateSwapchainKHR>(gdpa(device,"vkCreateSwapchainKHR")):nullptr;
           auto dswap=gdpa?reinterpret_cast<PFN_vkDestroySwapchainKHR>(gdpa(device,"vkDestroySwapchainKHR")):nullptr;
           auto images=gdpa?reinterpret_cast<PFN_vkGetSwapchainImagesKHR>(gdpa(device,"vkGetSwapchainImagesKHR")):nullptr;
           if(!dd||!cswap||!dswap||!images)result+="device cleanup/swapchain entry points unavailable";
           else {
            VkSurfaceFormatKHR fmt=fs[0];if(fn==1&&fmt.format==VK_FORMAT_UNDEFINED)fmt.format=VK_FORMAT_R8G8B8A8_UNORM;
            for(uint32_t k=0;k<fn&&k<fs.size();++k)if(fs[k].format==VK_FORMAT_R8G8B8A8_UNORM){fmt=fs[k];break;}
            VkExtent2D extent=sc.currentExtent;
            if(extent.width==UINT32_MAX){int w=ANativeWindow_getWidth(window),h=ANativeWindow_getHeight(window);extent.width=std::max(sc.minImageExtent.width,std::min(sc.maxImageExtent.width,static_cast<uint32_t>(std::max(1,w))));extent.height=std::max(sc.minImageExtent.height,std::min(sc.maxImageExtent.height,static_cast<uint32_t>(std::max(1,h))));}
            VkCompositeAlphaFlagBitsKHR alpha=VK_COMPOSITE_ALPHA_OPAQUE_BIT_KHR;
            if(!(sc.supportedCompositeAlpha&alpha)){alpha=static_cast<VkCompositeAlphaFlagBitsKHR>(sc.supportedCompositeAlpha&(~sc.supportedCompositeAlpha+1));}
            uint32_t count=sc.minImageCount;if(count<UINT32_MAX&&(!sc.maxImageCount||count<sc.maxImageCount))++count;
            if(!extent.width||!extent.height||!alpha)result+="invalid surface extent/alpha";
            else {
             VkSwapchainCreateInfoKHR si{};si.sType=VK_STRUCTURE_TYPE_SWAPCHAIN_CREATE_INFO_KHR;si.surface=surface;si.minImageCount=count;si.imageFormat=fmt.format;si.imageColorSpace=fmt.colorSpace;si.imageExtent=extent;si.imageArrayLayers=1;si.imageUsage=VK_IMAGE_USAGE_COLOR_ATTACHMENT_BIT;si.imageSharingMode=VK_SHARING_MODE_EXCLUSIVE;si.preTransform=sc.currentTransform;si.compositeAlpha=alpha;si.presentMode=VK_PRESENT_MODE_FIFO_KHR;si.clipped=VK_TRUE;
             VkSwapchainKHR swap=VK_NULL_HANDLE;VkResult sr=cswap(device,&si,nullptr,&swap);
             if(sr!=VK_SUCCESS)result+="swapchain failed ("+std::to_string(sr)+")";
             else {uint32_t ni=0;VkResult ir=images(device,swap,&ni,nullptr);result+=ir==VK_SUCCESS?"swapchain created; images "+std::to_string(ni)+"; extent "+std::to_string(extent.width)+"x"+std::to_string(extent.height)+"; no frame presented":"swapchain image query failed ("+std::to_string(ir)+")";dswap(device,swap,nullptr);}
            }
           }
           if(dd)dd(device,nullptr);
          }
         }
        }
        found=true;break;
       }
      }
     }
    }
    if(!found)result+="no verified combined graphics/present queue";
    ds(instance,surface,nullptr);
   }
  }
  if(destroy)destroy(instance,nullptr);
 }
 dlclose(lib);ANativeWindow_release(window);
 return env->NewStringUTF(result.c_str());
}
