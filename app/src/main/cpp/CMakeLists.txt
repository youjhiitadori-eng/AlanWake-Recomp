cmake_minimum_required(VERSION 3.22.1)
project(wakedroid LANGUAGES CXX)
add_library(wakedroid SHARED native-lib.cpp)
target_compile_features(wakedroid PRIVATE cxx_std_17)
