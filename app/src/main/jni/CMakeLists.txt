cmake_minimum_required(VERSION 3.22)
project(ring C)
add_library(ring SHARED ring.c)
target_compile_options(ring PRIVATE -Wall -Werror)
