import os
import sys
import unittest

sys.path.insert(0, os.path.dirname(os.path.dirname(os.path.abspath(__file__))))
sys.path.insert(0, os.path.dirname(os.path.abspath(__file__)))

from fusion_falso import FusionFalso, novo_client, subir  # noqa: E402

from fusion_client import FusionError  # noqa: E402


class TestCriarFaturaAp(unittest.TestCase):
    @classmethod
    def setUpClass(cls):
        cls.srv, cls.base = subir()

    @classmethod
    def tearDownClass(cls):
        cls.srv.shutdown()

    def setUp(self):
        self.client = novo_client(self.base)

    def test_cria_fatura(self):
        criada = self.client.post("invoices", {"InvoiceNumber": "NF-1"})
        self.assertEqual(criada["InvoiceId"], 300000123)
        self.assertIn("resourceitem+json", FusionFalso.recebidos[-1][3])

    def test_erro_traz_corpo_do_fusion(self):
        with self.assertRaises(FusionError) as ctx:
            self.client.post("invoices", {"InvoiceNumber": "INVALIDO"})
        self.assertEqual(ctx.exception.status, 400)
        self.assertIn("Supplier invalido", ctx.exception.body)


if __name__ == "__main__":
    unittest.main()
