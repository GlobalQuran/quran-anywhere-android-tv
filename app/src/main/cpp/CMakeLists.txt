cmake_minimum_required(VERSION 3.22.1)
project(gqtv CXX C)
set(CMAKE_CXX_STANDARD 17)

# Brotli's decoder and Google's woff2 decoder (both MIT), so the Madani mushaf page fonts, which are published as .woff2, can be turned into the .ttf files Android can load.
file(GLOB BROTLI_SRC third_party/brotli/common/*.c third_party/brotli/dec/*.c)
file(GLOB WOFF2_SRC third_party/woff2/src/*.cc)
list(FILTER WOFF2_SRC EXCLUDE REGEX ".*(woff2_compress|woff2_decompress|woff2_enc|woff2_info|convert_woff2ttf).*")

add_library(gqwoff2 SHARED woff2jni.cc ${WOFF2_SRC} ${BROTLI_SRC})
target_include_directories(gqwoff2 PRIVATE third_party/woff2/include third_party/woff2/src third_party/brotli/include third_party/brotli)
target_compile_definitions(gqwoff2 PRIVATE BROTLI_BUILD_ENC_EXTRA_API=0)
target_link_libraries(gqwoff2 log)
# Play requires 16 KB memory page alignment for native libraries (NDK 27 still links with 4 KB unless told).
target_link_options(gqwoff2 PRIVATE -Wl,-z,max-page-size=16384)
