import os
import sys
import unittest

sys.path.insert(0, os.path.dirname(os.path.dirname(os.path.abspath(__file__))))
sys.path.insert(0, os.path.dirname(os.path.abspath(__file__)))

from fusion_falso import FusionFalso, novo_client, subir  # noqa: E402

from fusion_client import bip  # noqa: E402


class TestBiPublisher(unittest.TestCase):
    @classmethod
    def setUpClass(cls):
        cls.srv, cls.base = subir()

    @classmethod
    def tearDownClass(cls):
        cls.srv.shutdown()

    def test_devolve_csv(self):
        client = novo_client(self.base)
        csv = bip.executar_relatorio(client, "/Custom/Teste.xdo", {"P_DATA": "2026-12-01"})
        self.assertEqual(csv, b"ID,VALOR\n1,10.5\n")
        _, _, corpo, ctype = FusionFalso.recebidos[-1]
        self.assertIn(b"<pub:reportAbsolutePath>/Custom/Teste.xdo</pub:reportAbsolutePath>", corpo)
        self.assertIn(b"<pub:name>P_DATA</pub:name>", corpo)
        self.assertIn("soap+xml", ctype)


if __name__ == "__main__":
    unittest.main()
