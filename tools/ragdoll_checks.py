"""Checks the ragdolls (fr.limbbylimb.ragdoll) without the game, in a few seconds.

Compiles that package with nothing but JOML (it must not need the game: only its `level` package may), and runs
tools/ragdoll/RagdollChecks.java on it. Needs a JDK 17 or later and JOML in Gradle's cache (any build puts it there).

    python tools/ragdoll_checks.py [part of a scene's name]
"""
import os
import pathlib
import subprocess
import sys
import tempfile

ROOT = pathlib.Path(__file__).resolve().parent.parent
GRADLE = pathlib.Path(os.environ.get("GRADLE_USER_HOME", pathlib.Path.home() / ".gradle"))


def main():
    jars = [jar for jar in GRADLE.glob("caches/modules-2/files-2.1/org.joml/joml/*/*/joml-*.jar") if "sources" not in jar.name]
    if not jars:
        sys.exit("JOML is not in Gradle's cache: build the mod once")
    home = os.environ.get("JAVA_HOME")
    tool = lambda name: str(pathlib.Path(home, "bin", name)) if home else name
    sources = [str(path) for path in (ROOT / "src/main/java/fr/limbbylimb/ragdoll").glob("*.java")]
    with tempfile.TemporaryDirectory() as out:
        compiled = subprocess.run([tool("javac"), "-encoding", "UTF-8", "--release", "17", "-Xlint:all", "-cp", str(jars[0]), "-d", out, *sources,
                                   str(ROOT / "tools/ragdoll/RagdollChecks.java")])
        if compiled.returncode:
            sys.exit(compiled.returncode)
        sys.exit(subprocess.run([tool("java"), "-cp", os.pathsep.join([str(jars[0]), out]), "RagdollChecks", *sys.argv[1:]]).returncode)


main()
