"""Checks the ragdolls (fr.limbbylimb.ragdoll) without the game, in a few seconds.

Compiles that package with nothing but JOML (it must not need the game: only its `level` package may), and runs
tools/ragdoll/RagdollChecks.java on it, then HalfChecks.java, the halves of a split body (client.gore.HalfRagdoll). Needs a JDK 17 or later and JOML in Gradle's cache (any build puts it there).

    python tools/ragdoll_checks.py [part of a scene's name | halves]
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
    gore = ROOT / "src/main/java/fr/limbbylimb/client/gore"
    sources += [str(gore / "HalfRagdoll.java"), str(gore / "HalfTuning.java"), str(ROOT / "tools/ragdoll/HalfChecks.java")]
    with tempfile.TemporaryDirectory() as out:
        compiled = subprocess.run([tool("javac"), "-encoding", "UTF-8", "--release", "17", "-Xlint:all", "-cp", str(jars[0]), "-d", out, *sources,
                                   str(ROOT / "tools/ragdoll/RagdollChecks.java")])
        if compiled.returncode:
            sys.exit(compiled.returncode)
        java = [tool("java"), "-cp", os.pathsep.join([str(jars[0]), out])]
        checks = [[*java, "RagdollChecks", *sys.argv[1:]]] if sys.argv[1:] != ["halves"] else []
        if sys.argv[1:] in ([], ["halves"]):
            checks.append([*java, *os.environ.get("HALVES_JAVA", "").split(), "fr.limbbylimb.client.gore.HalfChecks"])
        sys.exit(max(subprocess.run(check).returncode for check in checks))


main()
