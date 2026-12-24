package cn.kuzuanpa.ktfruaddon;

import cpw.mods.fml.common.Loader;
import cpw.mods.fml.relauncher.FMLRelaunchLog;
import cpw.mods.fml.relauncher.ReflectionHelper;
import cpw.mods.fml.relauncher.Side;
import net.minecraft.init.Bootstrap;
import net.minecraft.launchwrapper.LaunchClassLoader;

import java.io.File;
import java.net.URL;
import java.util.Collections;

/** Vanilla registries for simulated worlds. FML requires LaunchClassLoader as its parent. */
public final class ForgeRegression {
    private ForgeRegression() {}

    public static void launch(Class<?> test) throws Exception {
        String[] paths = System.getProperty("java.class.path").split(File.pathSeparator);
        URL[] urls = new URL[paths.length];
        for (int i = 0; i < paths.length; i++) urls[i] = new File(paths[i]).toURI().toURL();
        try (LaunchClassLoader launch = new LaunchClassLoader(urls)) {
            launch.loadClass(test.getName()).getMethod("run").invoke(null);
        }
    }

    public static void bootstrap() {
        ReflectionHelper.setPrivateValue(FMLRelaunchLog.class, null, Side.SERVER, "side");
        Loader.injectData("7", "10", "99", "99", "1.7.10", "stable", new File("."), Collections.emptyList());
        Bootstrap.func_151354_b();
    }
}
