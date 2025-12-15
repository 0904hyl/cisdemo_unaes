# Copyright (C) 2009 The Android Open Source Project
#
# Licensed under the Apache License, Version 2.0 (the "License");
# you may not use this file except in compliance with the License.
# You may obtain a copy of the License at
#
#      http://www.apache.org/licenses/LICENSE-2.0
#
# Unless required by applicable law or agreed to in writing, software
# distributed under the License is distributed on an "AS IS" BASIS,
# WITHOUT WARRANTIES OR CONDITIONS OF ANY KIND, either express or implied.
# See the License for the specific language governing permissions and
# limitations under the License.

LOCAL_PATH := $(call my-dir)

# First module (libbscisjni)
include $(CLEAR_VARS)
LOCAL_C_INCLUDES += \
    $(JNI_H_INCLUDE) \
    $(LOCAL_PATH)/include/ \
    $(LOCAL_PATH)/include/nlsutils/

LOCAL_SRC_FILES += \
    ./bscisjni.c \
    ./bmp.c

LOCAL_LDLIBS := -ldl -lGLESv1_CM -lGLESv2 -llog -landroid
LOCAL_PRELINK_MODULE := false
LOCAL_LDFLAGS += -fPIC
LOCAL_MODULE := libbscisjni
LOCAL_MULTILIB := 64
include $(BUILD_SHARED_LIBRARY)
include $(CLEAR_VARS)

# Second module (erase)
include $(CLEAR_VARS)
LOCAL_MODULE := erase
APP_STL := c++_shared

LOCAL_CPPFLAGS := -frtti -fexceptions


LOCAL_C_INCLUDES += $(LOCAL_PATH)/include \
                    $(LOCAL_PATH)/include/rknn \

LOCAL_LDLIBS := -llog -landroid -lm  \
                -L$(LOCAL_PATH)/../jniLibs/arm64-v8a \
                -lopencv_world \
                -lrknnrt


LOCAL_SRC_FILES := erasejni.cpp

include $(BUILD_SHARED_LIBRARY)
