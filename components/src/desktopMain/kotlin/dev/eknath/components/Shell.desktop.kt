package dev.eknath.components

public actual val shellPlatform: ShellPlatform =
    if (System.getProperty("os.name").orEmpty().startsWith("Mac")) ShellPlatform.Apple else ShellPlatform.Material
