"""Build Home Lite with the Android SDK and JDK 17, without Gradle."""
import argparse
import os
import pathlib
import subprocess
import zipfile

ROOT = pathlib.Path(__file__).resolve().parent
SOURCE = ROOT / "app/src/main"


def main():
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("--sdk", type=pathlib.Path, default=os.getenv("ANDROID_HOME"))
    parser.add_argument("--java-home", type=pathlib.Path, default=os.getenv("JAVA_HOME"))
    parser.add_argument("--platform-jar", type=pathlib.Path)
    parser.add_argument("--build-tools", type=pathlib.Path)
    parser.add_argument("--ecj", type=pathlib.Path, help="Optional Eclipse compiler JAR")
    parser.add_argument("--keystore", type=pathlib.Path)
    parser.add_argument("--alias", default="androiddebugkey")
    args = parser.parse_args()
    if not args.java_home or not (args.sdk or (args.platform_jar and args.build_tools)):
        parser.error("Set JAVA_HOME and ANDROID_HOME, or provide the explicit paths.")
    jar = (args.platform_jar or args.sdk / "platforms/android-34/android.jar").resolve()
    tools = (args.build_tools or args.sdk / "build-tools/34.0.0").resolve()
    java_bin = args.java_home.resolve() / "bin"
    ext = ".exe" if os.name == "nt" else ""
    java = java_bin / ("java" + ext)
    build = ROOT / "build"
    build.mkdir(exist_ok=True)
    generated = build / "generated"
    classes = build / "classes"
    dex = build / "dex"
    for directory in (generated, classes, dex):
        directory.mkdir(exist_ok=True)

    def run(*command):
        subprocess.run([str(part) for part in command], check=True)

    resources = build / "resources.zip"
    unsigned = build / "unsigned.apk"
    aligned = build / "aligned.apk"
    result = build / "home-lite.apk"
    manifest = build / "AndroidManifest.xml"
    manifest.write_text(SOURCE.joinpath("AndroidManifest.xml").read_text().replace(
        '<manifest xmlns:', '<manifest package="com.eloooong.homelite" xmlns:', 1
    ), encoding="utf-8")
    run(tools / ("aapt2" + ext), "compile", "--dir", SOURCE / "res", "-o", resources)
    run(tools / ("aapt2" + ext), "link", "-I", jar, "--manifest", manifest,
        "--java", generated, "-A", SOURCE / "assets", "-o", unsigned, resources)
    sources = list(SOURCE.joinpath("java").rglob("*.java")) + list(generated.rglob("*.java"))
    compiler = [java, "-jar", args.ecj.resolve(), "-8"] if args.ecj else [
        java_bin / ("javac" + ext), "-source", "8", "-target", "8"]
    run(*compiler, "-proc:none", "-encoding", "UTF-8", "-classpath", jar,
        "-d", classes, *sources)
    run(java, "-cp", tools / "lib/d8.jar", "com.android.tools.r8.D8", "--release",
        "--min-api", "26", "--lib", jar, "--output", dex, *classes.rglob("*.class"))
    with zipfile.ZipFile(unsigned, "a", zipfile.ZIP_DEFLATED) as apk:
        apk.write(dex / "classes.dex", "classes.dex")
    run(tools / ("zipalign" + ext), "-f", "4", unsigned, aligned)

    key = (args.keystore or build / "debug.keystore").resolve()
    if not args.keystore:
        os.environ["HOME_LITE_STOREPASS"] = "android"
        if not key.exists():
            run(java_bin / ("keytool" + ext), "-genkeypair", "-keystore", key,
                "-storetype", "PKCS12", "-storepass:env", "HOME_LITE_STOREPASS",
                "-alias", args.alias, "-keyalg", "RSA", "-keysize", "2048",
                "-validity", "10000", "-dname", "CN=Android Debug,O=Android,C=US")
    if not os.getenv("HOME_LITE_STOREPASS"):
        parser.error("Set HOME_LITE_STOREPASS for the supplied keystore.")
    signer = tools / "lib/apksigner.jar"
    run(java, "-jar", signer, "sign", "--ks", key,
        "--ks-key-alias", args.alias, "--ks-pass", "env:HOME_LITE_STOREPASS",
        "--out", result, aligned)
    run(java, "-jar", signer, "verify", "--verbose", result)
    print(result)


if __name__ == "__main__":
    main()
