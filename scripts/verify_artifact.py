"""Bounded, standard-library-only inspection of the upload JAR after Maven verify."""
from pathlib import Path
import re
import struct
import xml.etree.ElementTree as ET
import zipfile

ROOT = Path(__file__).resolve().parents[1]
PACKAGE = "io/github/stealingdapenta/enchantxp/"
MAIN = "io.github.stealingdapenta.enchantxp.EnchantXpPlugin"
API_VERSION = "26.3"
JAVA_RELEASE = "25"
BYTECODE_MAJOR = 69
SPIGOT_API = "26.3-R0.1-20261123.204233-11"
FORBIDDEN_REFERENCES = (
    b"io/papermc/", b"com/destroystokyo/paper/", b"net/minecraft/",
    b"org/bukkit/craftbukkit/", b"org/bukkit/persistence/", b"java/lang/reflect/",
    b"org/junit/", b"org/mockito/", b"net/bytebuddy/", b"org/objenesis/",
)
NS = {"m": "http://maven.apache.org/POM/4.0.0"}


def require(condition, message):
    if not condition:
        raise ValueError(message)


def check_api_version(metadata):
    api_values = []
    for line_number, line in enumerate(metadata.splitlines(), start=1):
        if not line.strip() or line.startswith(" ") or line.lstrip("\t").startswith("#"):
            continue
        # Restrict the root to plain block keys so alternate YAML spellings cannot hide a duplicate.
        key = re.match(r"([A-Za-z][A-Za-z0-9_-]*)[ \t]*:(?:[ \t]+|$)", line)
        require(key is not None, f"Cannot verify api-version: expected a plain root key in plugin.yml at line {line_number}")
        if key[1] == "api-version":
            api_values.append(line[key.end():])
    require(len(api_values) == 1 and re.fullmatch(rf"'{re.escape(API_VERSION)}'(?:[ \t]+#.*)?[ \t]*", api_values[0]),
            f"Expected exactly one quoted api-version '{API_VERSION}'")


def inspect_jar(artifact, version):
    with zipfile.ZipFile(artifact) as jar:
        entries = jar.infolist()
        names = [entry.filename for entry in entries]
        require(len(entries) <= 512, "Too many archive entries")
        require(len(names) == len(set(names)), "Duplicate archive entries")
        require(sum(entry.file_size for entry in entries) <= 16 * 1024 * 1024, "Archive too large")
        require(all(entry.file_size <= 4 * 1024 * 1024 for entry in entries), "Oversized entry")
        for required in ("plugin.yml", "config.yml", "META-INF/LICENSE", "META-INF/maven/io.github.stealingdapenta/enchantxp/pom.xml"):
            require(required in names, "Missing " + required)
        require("paper-plugin.yml" not in names, "Paper-only metadata must not be bundled")
        classes = 0
        for name in names:
            if not name.endswith(".class"):
                continue
            require(name.startswith(PACKAGE), "Bundled third-party or test class: " + name)
            require("/testsupport/" not in name and
                    not name.rsplit("/", 1)[-1].startswith(("ServerFixture", "MemoryItemMeta", "MemoryBookMeta")) and
                    not name.endswith("Test.class"), "Bundled test class: " + name)
            data = jar.read(name)
            require(len(data) >= 8 and data[:4] == b"\xca\xfe\xba\xbe", "Invalid class: " + name)
            minor, major = struct.unpack(">HH", data[4:8])
            require(major == BYTECODE_MAJOR and minor == 0, f"Expected bytecode {BYTECODE_MAJOR}.0, got {major}.{minor}: {name}")
            require(not any(reference in data for reference in FORBIDDEN_REFERENCES), "Forbidden runtime reference: " + name)
            classes += 1
        require(classes > 0, "No plugin bytecode")
        require(MAIN.replace(".", "/") + ".class" in names, "Missing main class")
        metadata = jar.read("plugin.yml").decode("utf-8")
        check_api_version(metadata)
        for key, value in (("name", "EnchantXP"), ("version", version), ("main", MAIN)):
            require(re.search(r"(?m)^" + key + r":\s*" + re.escape(value) + r"\s*$", metadata), "Incorrect plugin " + key)
        embedded = ET.fromstring(jar.read("META-INF/maven/io.github.stealingdapenta/enchantxp/pom.xml"))
        require(embedded.findtext("m:version", namespaces=NS) == version, "Embedded Maven version mismatch")
        require(embedded.findtext("m:properties/m:maven.compiler.release", namespaces=NS) == JAVA_RELEASE, "Compiler release mismatch")
        require(embedded.findtext("m:properties/m:spigot.version", namespaces=NS) == SPIGOT_API, "Spigot API pin mismatch")
        dependency = embedded.find("m:dependencies/m:dependency[m:artifactId='spigot-api']", namespaces=NS)
        require(dependency is not None and
                dependency.findtext("m:groupId", namespaces=NS) == "org.spigotmc" and
                dependency.findtext("m:scope", namespaces=NS) == "provided" and
                dependency.findtext("m:version", namespaces=NS) == "${spigot.version}", "Expected provided pinned Spigot API")
        properties = jar.read("META-INF/maven/io.github.stealingdapenta/enchantxp/pom.properties").decode("utf-8")
        require("version=" + version in properties.splitlines(), "Maven properties version mismatch")
        return classes


def main():
    pom = ET.parse(ROOT / "pom.xml").getroot()
    version = pom.findtext("m:version", namespaces=NS)
    artifact = ROOT / "target" / f"enchantxp-{version}.jar"
    require(artifact.is_file(), f"Missing exact upload JAR: {artifact}")
    artifacts = sorted(path.name for path in artifact.parent.glob("enchantxp-*.jar"))
    require(artifacts == [artifact.name], f"Expected exactly one upload JAR named {artifact.name}, found: {', '.join(artifacts)}")
    classes = inspect_jar(artifact, version)
    print(f"PASS: {artifact} ({classes} own classes, all bytecode {BYTECODE_MAJOR}; metadata and package/reference checks passed)")


if __name__ == "__main__":
    main()
