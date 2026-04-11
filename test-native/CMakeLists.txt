cmake_minimum_required(VERSION 3.22.1)

project(llama_test CXX)

include(FetchContent)

set(CMAKE_POSITION_INDEPENDENT_CODE ON)
set(BUILD_SHARED_LIBS OFF)

set(LLAMA_BUILD_COMMON ON CACHE BOOL "" FORCE)
set(GGML_OPENMP OFF CACHE BOOL "" FORCE)
set(GGML_LLAMAFILE OFF CACHE BOOL "" FORCE)
set(GGML_METAL ON CACHE BOOL "" FORCE)

FetchContent_Declare(
    json
    GIT_REPOSITORY https://github.com/nlohmann/json
    GIT_TAG        v3.11.3
    GIT_SHALLOW    TRUE
)
FetchContent_MakeAvailable(json)

FetchContent_Declare(
    llama.cpp
    GIT_REPOSITORY https://github.com/ggml-org/llama.cpp.git
    GIT_TAG        b8763
    GIT_SHALLOW    TRUE
)
FetchContent_MakeAvailable(llama.cpp)

add_executable(llama_test test.cpp)
target_link_libraries(llama_test PRIVATE common llama nlohmann_json)
target_compile_features(llama_test PRIVATE cxx_std_17)
