cmake_minimum_required(VERSION 3.22.1)
project("omnioffice_engine")

add_library(omnioffice_engine SHARED native_engine.cpp)

find_library(log-lib log)
target_link_libraries(omnioffice_engine ${log-lib})
