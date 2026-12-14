import json
import unittest
from pathlib import Path
from route import diagnose


class RouteTests(unittest.TestCase):
    def test_shared_cases(self):
        for halls, start, links, expected in json.loads(
                (Path(__file__).parents[1] / 'routes.json').read_text()):
            with self.subTest(halls=halls, links=links):
                self.assertEqual(expected, diagnose(halls, start, [(s, *s) for s in links]))
