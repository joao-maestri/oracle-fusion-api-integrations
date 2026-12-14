import os
import sys
import unittest

sys.path.insert(0, os.path.dirname(os.path.dirname(os.path.abspath(__file__))))
sys.path.insert(0, os.path.dirname(os.path.abspath(__file__)))

from fusion_falso import FusionFalso, novo_client, subir  # noqa: E402

from fusion_client import FusionClient, FusionConfig  # noqa: E402


class TestListarFornecedores(unittest.TestCase):
    @classmethod
    def setUpClass(cls):
        cls.srv, cls.base = subir()

    @classmethod
    def tearDownClass(cls):
        cls.srv.shutdown()

    def setUp(self):
        self.client = novo_client(self.base)

    def test_paginacao_percorre_todas_as_paginas(self):
        itens = list(self.client.paginate("suppliers", limit=3))
        self.assertEqual([f["SupplierId"] for f in itens], list(range(1, 8)))
        self.assertEqual([r[2]["offset"] for r in FusionFalso.recebidos], ["0", "3", "6"])
        self.assertTrue(FusionFalso.recebidos[0][3].startswith("Basic "))

    def test_retry_em_503(self):
        FusionFalso.falhas_restantes = 2
        self.assertEqual(len(list(self.client.paginate("suppliers", limit=100))), 7)

    def test_exige_credenciais(self):
        with self.assertRaises(ValueError):
            FusionClient(FusionConfig(self.base))


if __name__ == "__main__":
    unittest.main()
