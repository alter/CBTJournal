FROM --platform=linux/amd64 eclipse-temurin:17-jdk-jammy

ENV ANDROID_HOME=/opt/android-sdk
ENV ANDROID_SDK_ROOT=${ANDROID_HOME}
ENV PATH="${PATH}:${ANDROID_HOME}/cmdline-tools/latest/bin:${ANDROID_HOME}/platform-tools:${ANDROID_HOME}/emulator"

RUN apt-get update && apt-get install -y --no-install-recommends \
    unzip \
    wget \
    git \
    && rm -rf /var/lib/apt/lists/*

ARG CMDLINE_TOOLS_VERSION=11076708
RUN mkdir -p ${ANDROID_HOME}/cmdline-tools && \
    wget -q "https://dl.google.com/android/repository/commandlinetools-linux-${CMDLINE_TOOLS_VERSION}_latest.zip" -O /tmp/cmdline-tools.zip && \
    unzip -q /tmp/cmdline-tools.zip -d ${ANDROID_HOME}/cmdline-tools && \
    mv ${ANDROID_HOME}/cmdline-tools/cmdline-tools ${ANDROID_HOME}/cmdline-tools/latest && \
    rm /tmp/cmdline-tools.zip

RUN yes | sdkmanager --licenses > /dev/null 2>&1 && \
    sdkmanager \
    "platforms;android-35" \
    "build-tools;35.0.0" \
    "platform-tools" \
    "ndk;27.2.12479018" \
    "cmake;3.22.1"

ENV ANDROID_NDK_HOME=${ANDROID_HOME}/ndk/27.2.12479018

RUN useradd -m -s /bin/bash builder && \
    mkdir -p /home/builder/.gradle /home/builder/.cmake-fetch && \
    chown -R builder:builder /home/builder/.gradle /home/builder/.cmake-fetch && \
    chown -R builder:builder ${ANDROID_HOME}

ENV GRADLE_USER_HOME=/home/builder/.gradle

USER builder

WORKDIR /project

ENTRYPOINT ["./gradlew"]
CMD ["assembleDebug"]
