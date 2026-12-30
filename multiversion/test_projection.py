"""Test the strict official export parser; native compare supplies the independent authority."""
import unittest
from verify_projection import routing, normalize_export

class ProjectionTests(unittest.TestCase):
    def test_matrix(self):
        flags,targets,profiles,origins=routing()
        self.assertEqual(len(targets),24)
        self.assertEqual(len(profiles),4)
        self.assertEqual(set(targets.values()),set(origins))
        self.assertEqual(set(flags),{'legacy','modern','shared','keepimport'})

    def test_selected_and_inactive(self):
        source='start\n//? if legacy {\nold\n//?} else {\n/*new\n*///?}\nend\n'
        self.assertEqual(normalize_export(source,{'legacy'},{'legacy'},1),'start\nold\nend\n')

    def test_wrong_comment_state(self):
        source='//? if legacy {\nold\n//?}\n'
        with self.assertRaises(AssertionError):
            normalize_export(source,{'legacy'},set(),1)

    def test_unknown_flag(self):
        with self.assertRaises(AssertionError):
            normalize_export('//? if extra {\nbody\n//?}\n',{'legacy'},{'legacy'},1)

    def test_unreviewed_block_count(self):
        with self.assertRaises(AssertionError):
            normalize_export('//? if legacy {\nbody\n//?}\n',{'legacy'},{'legacy'},2)

if __name__=='__main__':
    unittest.main(verbosity=2)
