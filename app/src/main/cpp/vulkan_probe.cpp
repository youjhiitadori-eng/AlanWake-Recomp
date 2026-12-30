#include <jni.h>
#include <vulkan/vulkan.h>
#include <dlfcn.h>
#include <string>
#include <vector>
#include <cstring>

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
 auto devices=reinterpret_cast<PFN_vkEnumeratePhysicalDevices>(gpa(instance,"vkEnumeratePhysicalDevices"));
 auto props=reinterpret_cast<PFN_vkGetPhysicalDeviceProperties>(gpa(instance,"vkGetPhysicalDeviceProperties"));
 if(!destroy){dlclose(lib);return env->NewStringUTF("Vulkan probe: destroy function missing; instance cleanup unavailable");}
 uint32_t count=0;rc=devices?devices(instance,&count,nullptr):VK_ERROR_INITIALIZATION_FAILED;
 if(rc==VK_SUCCESS&&count>0&&count<256&&props){
  std::vector<VkPhysicalDevice> list(count);rc=devices(instance,&count,list.data());
  if((rc==VK_SUCCESS||rc==VK_INCOMPLETE)&&count>0){VkPhysicalDeviceProperties p{};props(list[0],&p);result+="Android loader OK; GPU "+std::string(p.deviceName)+"; API "+std::to_string(VK_VERSION_MAJOR(p.apiVersion))+"."+std::to_string(VK_VERSION_MINOR(p.apiVersion))+"."+std::to_string(VK_VERSION_PATCH(p.apiVersion))+"; presentation not tested";}
  else result+="physical device enumeration failed";
 }else result+="no usable physical device";
 destroy(instance,nullptr);dlclose(lib);return env->NewStringUTF(result.c_str());
}
