# dexvm: a Dalvik bytecode VM in C.
#
#   make          build ./dexvm
#   make test     compile the Java tests (javac, then d8 into dex), run each
#                 on the real JVM and on dexvm; the output must be the same
#
# Light on purpose (small machine): -O2, 2 jobs at most, nice.

CC ?= cc
CFLAGS ?= -O2 -g
CFLAGS += -std=c11 -fno-strict-aliasing -Wall -Wextra -Wno-unused-parameter
CFLAGS += -D_GNU_SOURCE $(shell pkg-config --cflags sdl2 cairo-ft fontconfig)
LDLIBS = -lm -lz $(shell pkg-config --libs sdl2 cairo-ft fontconfig)

SOURCES = main.c dex.c vm.c interp.c jlang.c apk.c android.c gfx.c
OBJECTS = $(SOURCES:.c=.o)

SDK ?= $(HOME)/Android/Sdk
D8 = $(SDK)/build-tools/36.0.0/d8
ANDROID_JAR = $(SDK)/platforms/android-34/android.jar

TESTS = $(basename $(notdir $(wildcard tests/*.java)))
BUILD = tests/build

all: dexvm framework.dex

dexvm: $(OBJECTS)
	$(CC) $(CFLAGS) -o $@ $(OBJECTS) $(LDLIBS)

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

# Every test: tests/Name.java with a main(); its classes go into one dex
$(BUILD)/%/classes.dex: tests/%.java
	@rm -rf $(BUILD)/$* && mkdir -p $(BUILD)/$*/classes
	javac -Xlint:-options --release 8 -d $(BUILD)/$*/classes $<
	nice $(D8) --min-api 14 --lib $(ANDROID_JAR) --output $(BUILD)/$* $$(find $(BUILD)/$*/classes -name '*.class')

test: dexvm $(foreach t,$(TESTS),$(BUILD)/$(t)/classes.dex)
	@fail=0; for t in $(TESTS); do \
	    java -cp $(BUILD)/$$t/classes $$t > $(BUILD)/$$t/expected.txt 2>&1; \
	    ./dexvm $(BUILD)/$$t/classes.dex $$t > $(BUILD)/$$t/actual.txt 2>&1; \
	    if cmp -s $(BUILD)/$$t/expected.txt $(BUILD)/$$t/actual.txt; then echo "same   $$t"; \
	    else echo "DIFFERENT $$t"; diff $(BUILD)/$$t/expected.txt $(BUILD)/$$t/actual.txt | head -20; fail=1; fi; \
	done; exit $$fail

clean:
	rm -f dexvm framework.dex $(OBJECTS)
	rm -rf $(BUILD) build

.PHONY: all test clean
.PRECIOUS: $(BUILD)/%/classes.dex
