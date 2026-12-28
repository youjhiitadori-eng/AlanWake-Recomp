LOCAL_PATH := $(call my-dir)
include $(CLEAR_VARS)
LOCAL_MODULE := alanwake
LOCAL_SRC_FILES := main.cpp
LOCAL_LDLIBS := -landroid -llog -lvulkan -lEGL -lGLESv3
include $(BUILD_SHARED_LIBRARY)
# Unsupported alternative; use CMake.
