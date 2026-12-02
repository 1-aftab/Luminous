# Third-party notices

This module vendors the native ad-block client from [Edsuns/AdblockAndroid](https://github.com/Edsuns/AdblockAndroid), pinned to upstream commit `a585487eb19328f635a5b7b983fa38d4c97f2bc8`, adapted from [Brave's ad-block engine](https://github.com/brave/ad-block). The Kotlin JNI client and the AdblockAndroid library are distributed under LGPL-2.1; the embedded Brave-derived C++ files are marked MPL-2.0 in their source headers. The original notices are retained in source files. See `LICENSE.LGPL-2.1` and the MPL-2.0 text in `LICENSE.MPL-2.0`.

The upstream JNI source has been adapted to remove a Timber logging dependency, NUL-terminate buffers passed into the C++ parser, and safely handle null match results. The native matching code is otherwise vendored. Filter lists remain the property of their respective publishers and are downloaded from their HTTPS subscription endpoints at runtime.
