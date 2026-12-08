# dexvm: a Dalvik bytecode VM in C.
#
#   make          build ./dexvm
#   make test     compile the Java tests (javac, then d8 into dex), run each
#                 on the real JVM and on dexvm; the output must be the same.
#                 A test with a C file (tests/Name.c) uses JNI: the C file is
#                 compiled for the PC (for the real JVM) and for ARM64 (for
#                 dexvm, which runs it in arm64emu)
#
# Native libraries (JNI) need arm64emu next to this folder (../arm64emu, or
# ARM64EMU=path); without it dexvm builds, but cannot load any.
#
# Light on purpose (small machine): -O2, 2 jobs at most, nice.

CC ?= cc
CFLAGS ?= -O2 -g
CFLAGS += -std=c11 -fno-strict-aliasing -Wall -Wextra -Wno-unused-parameter
CFLAGS += -D_GNU_SOURCE $(shell pkg-config --cflags sdl2 cairo-ft fontconfig)
LDLIBS = -lm -lz $(shell pkg-config --libs sdl2 cairo-ft fontconfig)

SOURCES = main.c dex.c vm.c interp.c jlang.c apk.c android.c gfx.c jni.c
OBJECTS = $(SOURCES:.c=.o)

ARM64EMU ?= ../arm64emu
ifneq ($(wildcard $(ARM64EMU)/arm64emu.h),)
CFLAGS += -I$(ARM64EMU)
EMULATOR = $(ARM64EMU)/libarm64emu.a
LDLIBS += $(EMULATOR) -lpthread
else
CFLAGS += -DDEXVM_NO_JNI
EMULATOR =
endif

SDK ?= $(HOME)/Android/Sdk
D8 = $(SDK)/build-tools/36.0.0/d8
ANDROID_JAR = $(SDK)/platforms/android-34/android.jar

TESTS = $(basename $(notdir $(wildcard tests/*.java)))
BUILD = tests/build

all: dexvm framework.dex

dexvm: $(OBJECTS) $(EMULATOR)
	$(CC) $(CFLAGS) -o $@ $(OBJECTS) $(LDLIBS)

# arm64emu as a library, built by its own Makefile
$(ARM64EMU)/libarm64emu.a: FORCE
	nice $(MAKE) -C $(ARM64EMU) libarm64emu.a
FORCE:

jni.o: jni.c vm.h jninames.h $(wildcard $(ARM64EMU)/arm64emu.h $(ARM64EMU)/cpu.h)

# The Android framework, in Java (framework/src), compiled into one dex. It
# defines android.* itself, so javac sees only the JDK; d8 gets android.jar
# for java.* (its android.* classes are overridden by ours).
FRAMEWORK_SOURCES = $(shell find framework/src -name '*.java')
framework.dex: $(FRAMEWORK_SOURCES)
	@rm -rf build/framework && mkdir -p build/framework/classes
	javac -Xlint:-options --release 8 -encoding UTF-8 -d build/framework/classes $(FRAMEWORK_SOURCES)
	nice $(D8) --min-api 14 --lib $(ANDROID_JAR) --output build/framework $$(find build/framework/classes -name '*.class')
	cp build/framework/classes.dex $@

%.o: %.c vm.h
	$(CC) $(CFLAGS) -c -o $@ $<

# JNI tests: tests/Name.c as libName.so, for the PC and for ARM64 (no C
# library for ARM64: tests/arm64-include has the one header jni.h includes).
# -ffp-contract=off: no fused multiply-add, so both compute the same.
JDK_INCLUDE = $(dir $(realpath $(shell command -v javac)))../include
NATIVE_TESTS = $(basename $(notdir $(wildcard tests/*.c)))
LIBFLAGS = -O2 -shared -fPIC -ffp-contract=off -fno-stack-protector -I$(JDK_INCLUDE) -I$(JDK_INCLUDE)/linux
$(BUILD)/native/lib%.so: tests/%.c
	@mkdir -p $(BUILD)/native
	$(CC) $(LIBFLAGS) -o $@ $<
$(BUILD)/arm64/lib%.so: tests/%.c
	@mkdir -p $(BUILD)/arm64
	clang --target=aarch64-linux-gnu $(LIBFLAGS) -Itests/arm64-include -nostdlib -fuse-ld=lld -o $@ $<
ifneq ($(EMULATOR),)
TEST_LIBS = $(foreach t,$(NATIVE_TESTS),$(BUILD)/native/lib$(t).so $(BUILD)/arm64/lib$(t).so)
endif

# Every test: tests/Name.java with a main(); its classes go into one dex
$(BUILD)/%/classes.dex: tests/%.java
	@rm -rf $(BUILD)/$* && mkdir -p $(BUILD)/$*/classes
	javac -Xlint:-options --release 8 -d $(BUILD)/$*/classes $<
	nice $(D8) --min-api 14 --lib $(ANDROID_JAR) --output $(BUILD)/$* $$(find $(BUILD)/$*/classes -name '*.class')

test: dexvm $(foreach t,$(TESTS),$(BUILD)/$(t)/classes.dex) $(TEST_LIBS)
	@fail=0; for t in $(TESTS); do \
	    if [ -f tests/$$t.c ] && [ -z "$(EMULATOR)" ]; then echo "skipped $$t (needs arm64emu)"; continue; fi; \
	    java --enable-native-access=ALL-UNNAMED -Djava.library.path=$(BUILD)/native \
	        -cp $(BUILD)/$$t/classes $$t > $(BUILD)/$$t/expected.txt 2>&1; \
	    DEXVM_LIBRARY_PATH=$(BUILD)/arm64 ./dexvm $(BUILD)/$$t/classes.dex $$t > $(BUILD)/$$t/actual.txt 2>&1; \
	    if cmp -s $(BUILD)/$$t/expected.txt $(BUILD)/$$t/actual.txt; then echo "same   $$t"; \
	    else echo "DIFFERENT $$t"; diff $(BUILD)/$$t/expected.txt $(BUILD)/$$t/actual.txt | head -20; fail=1; fi; \
	done; exit $$fail

# The JNI demo app (demo/jni-app): an APK built like a real one, with its
# native code for ARM64 in lib/arm64-v8a. Run it: ./dexvm --apk build/jni-demo.apk
AAPT2 = $(SDK)/build-tools/36.0.0/aapt2
DEMO = demo/jni-app
DEMO_JAVA = $(shell find $(DEMO)/src -name '*.java')
demo: build/jni-demo.apk
build/jni-demo.apk: $(DEMO)/AndroidManifest.xml $(wildcard $(DEMO)/res/*/*) $(DEMO_JAVA) $(DEMO)/jni/native-lib.c tools/apkadd.py
	@rm -rf build/demo && mkdir -p build/demo/classes build/demo/gen build/demo/lib
	$(AAPT2) compile --dir $(DEMO)/res -o build/demo/res.zip
	$(AAPT2) link -I $(ANDROID_JAR) --manifest $(DEMO)/AndroidManifest.xml --java build/demo/gen -o build/demo/base.apk build/demo/res.zip
	javac -Xlint:-options --release 8 -cp $(ANDROID_JAR) -d build/demo/classes $(DEMO_JAVA) $$(find build/demo/gen -name '*.java')
	nice $(D8) --min-api 19 --lib $(ANDROID_JAR) --output build/demo $$(find build/demo/classes -name '*.class')
	clang --target=aarch64-linux-gnu $(LIBFLAGS) -Itests/arm64-include -nostdlib -fuse-ld=lld -o build/demo/lib/libnative-lib.so $(DEMO)/jni/native-lib.c
	python3 -I tools/apkadd.py build/demo/base.apk $@ classes.dex=build/demo/classes.dex lib/arm64-v8a/libnative-lib.so=build/demo/lib/libnative-lib.so

clean:
	rm -f dexvm framework.dex $(OBJECTS)
	rm -rf $(BUILD) build

.PHONY: all test demo clean FORCE
.PRECIOUS: $(BUILD)/%/classes.dex
