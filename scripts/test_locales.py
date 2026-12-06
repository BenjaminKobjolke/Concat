"""Tests for the locale inventory's English catalog ownership."""

import json
import tempfile
import unittest
from pathlib import Path
from unittest.mock import patch

from scripts import locales


class InventoryTests(unittest.TestCase):
    def setUp(self) -> None:
        self.locale_dir = Path(tempfile.mkdtemp())
        (self.locale_dir / "en.json").write_text(
            json.dumps({"_": {"name": "English"}, "phoneEditor.slip": "Slip"}),
            encoding="utf-8",
        )

    def test_keeps_authored_english_key_without_a_code_reference(self) -> None:
        with patch.object(locales, "LOCALES", self.locale_dir), patch.object(
            locales, "code_keys", return_value=set()
        ):
            wanted, problems = locales.inventory()

        self.assertEqual({"phoneEditor.slip": "Slip"}, wanted)
        self.assertEqual([], problems)

    def test_reports_code_reference_without_english_entry(self) -> None:
        with patch.object(locales, "LOCALES", self.locale_dir), patch.object(
            locales, "code_keys", return_value={"common.untranslated"}
        ):
            wanted, problems = locales.inventory()

        self.assertEqual({"phoneEditor.slip": "Slip"}, wanted)
        self.assertEqual(
            ["no English: 'common.untranslated' - add it to en.json"], problems
        )


if __name__ == "__main__":
    unittest.main()
