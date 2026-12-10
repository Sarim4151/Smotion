cmake_minimum_required(VERSION 3.22.1)
project(smotion_llm LANGUAGES CXX)

set(CMAKE_CXX_STANDARD 17)
set(CMAKE_CXX_STANDARD_REQUIRED ON)

add_library(smotion_llm SHARED
    smotion_gguf_engine.cpp
    smotion_jni.cpp
)

target_include_directories(smotion_llm PRIVATE ${CMAKE_CURRENT_SOURCE_DIR})

target_compile_options(smotion_llm PRIVATE
    -O3
    -ffast-math
    -fno-exceptions
    -fno-rtti
    -fvisibility=hidden
)

if(ANDROID_ABI STREQUAL "arm64-v8a")
    target_compile_options(smotion_llm PRIVATE -march=armv8.2-a+dotprod+fp16)
endif()

find_library(log-lib log)
target_link_libraries(smotion_llm PRIVATE ${log-lib} pthread)
