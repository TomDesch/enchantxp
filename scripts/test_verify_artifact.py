"""Run after Maven verify; never modifies the built upload JAR."""
from io import BytesIO
import unittest
import zipfile
import xml.etree.ElementTree as ET
from verify_artifact import ROOT, NS, inspect_jar


class ArtifactCheckTest(unittest.TestCase):
    @classmethod
    def setUpClass(cls):
        cls.version = ET.parse(ROOT / "pom.xml").getroot().findtext("m:version", namespaces=NS)
        artifact = ROOT / "target" / ("enchantxp-" + cls.version + ".jar")
        with zipfile.ZipFile(artifact) as jar:
            cls.entries = {name: jar.read(name) for name in jar.namelist()}

    def archive(self, entries):
        stream = BytesIO()
        with zipfile.ZipFile(stream, "w") as jar:
            for name, data in entries.items():
                jar.writestr(name, data)
        stream.seek(0)
        return stream

    def test_valid_artifact_passes(self):
        self.assertGreater(inspect_jar(self.archive(self.entries), self.version), 0)

    def test_missing_license_is_rejected(self):
        entries = dict(self.entries)
        entries.pop("META-INF/LICENSE", None)
        with self.assertRaisesRegex(ValueError, "Missing META-INF/LICENSE"):
            inspect_jar(self.archive(entries), self.version)

    def test_metadata_resource_bytecode_and_dependency_defects_are_rejected(self):
        main = "io/github/stealingdapenta/enchantxp/EnchantXpPlugin.class"
        for defect in ("unquoted-api", "duplicate-api", "version", "resource", "bytecode", "preview", "spigot-pin", "server", "test", "test-support", "paper-reference", "paper-metadata"):
            entries = dict(self.entries)
            if defect == "unquoted-api":
                entries["plugin.yml"] = entries["plugin.yml"].replace(b"'26.3'", b"26.3")
            elif defect == "duplicate-api":
                entries["plugin.yml"] += b"\napi-version: 1.13\n"
            elif defect == "version":
                entries["plugin.yml"] = entries["plugin.yml"].replace(self.version.encode(), b"0.0.0-invalid")
            elif defect == "resource":
                del entries["config.yml"]
            elif defect == "bytecode":
                entries[main] = entries[main][:6] + bytes([0, 65]) + entries[main][8:]
            elif defect == "preview":
                entries[main] = entries[main][:4] + bytes([255, 255]) + entries[main][6:]
            elif defect == "spigot-pin":
                pom = "META-INF/maven/io.github.stealingdapenta/enchantxp/pom.xml"
                entries[pom] = entries[pom].replace(b"26.3-R0.1-20261123.204233-11", b"26.3-R0.1-SNAPSHOT")
            elif defect == "server":
                entries["org/bukkit/Server.class"] = entries[main]
            elif defect == "test":
                entries["org/junit/Test.class"] = entries[main]
            elif defect == "test-support":
                entries["io/github/stealingdapenta/enchantxp/testsupport/YamlDocuments.class"] = entries[main]
            elif defect == "paper-reference":
                entries[main] += b"com/destroystokyo/paper/Example"
            elif defect == "paper-metadata":
                entries["paper-plugin.yml"] = b"name: EnchantXP"
            with self.subTest(defect=defect), self.assertRaises(ValueError):
                inspect_jar(self.archive(entries), self.version)


if __name__ == "__main__":
    unittest.main()
