cmake_minimum_required(VERSION 3.18)
project(blorek_cpp LANGUAGES CXX)

add_library(blorek_cpp SHARED
    nucleo.cpp
    jni.cpp
)

target_compile_features(blorek_cpp PRIVATE cxx_std_17)
target_compile_options(blorek_cpp PRIVATE -O2 -fPIC -fvisibility=hidden -Wall -Wextra)
target_link_options(blorek_cpp PRIVATE -Wl,-z,max-page-size=16384 -Wl,-z,common-page-size=16384)
