# This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0. If a copy of the MPL was
# not distributed with this file, You can obtain one at https://mozilla.org/MPL/2.0/.
cmake_minimum_required(VERSION 3.16)
project(likhon-fcitx5 VERSION 0.2.1 LANGUAGES CXX)

set(CMAKE_CXX_STANDARD 20)
set(CMAKE_CXX_STANDARD_REQUIRED ON)
set(CMAKE_POSITION_INDEPENDENT_CODE ON)

find_package(Fcitx5Core REQUIRED)
find_package(Fcitx5Utils REQUIRED)

if(NOT LIKHON_VERSION)
  set(LIKHON_VERSION ${PROJECT_VERSION})
endif()
if(NOT LIKHON_FFI_LIB)
  message(FATAL_ERROR "LIKHON_FFI_LIB is required")
endif()
if(NOT LIKHON_FFI_INCLUDE)
  message(FATAL_ERROR "LIKHON_FFI_INCLUDE is required")
endif()

add_library(likhon MODULE likhon.cpp)
target_include_directories(likhon PRIVATE ${LIKHON_FFI_INCLUDE})
target_link_libraries(likhon PRIVATE
  Fcitx5::Core
  Fcitx5::Utils
  ${LIKHON_FFI_LIB}
  dl
  pthread
  m
)

configure_file(likhon.conf.in ${CMAKE_CURRENT_BINARY_DIR}/likhon.conf @ONLY)
configure_file(likhon.inputmethod.conf.in ${CMAKE_CURRENT_BINARY_DIR}/likhon.inputmethod.conf @ONLY)

install(TARGETS likhon LIBRARY DESTINATION ${FCITX_INSTALL_ADDONDIR})
install(FILES ${CMAKE_CURRENT_BINARY_DIR}/likhon.conf DESTINATION ${FCITX_INSTALL_PKGDATADIR}/addon)
install(FILES ${CMAKE_CURRENT_BINARY_DIR}/likhon.inputmethod.conf
  DESTINATION ${FCITX_INSTALL_PKGDATADIR}/inputmethod
  RENAME likhon.conf
)
