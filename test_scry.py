"""Offline tests: link parsing and argument handling. No TV needed. Run: .venv/bin/python -m unittest -v"""
import unittest

from scry import key_name, video_id_from_link

ID = "J6Rg8rZ2sAo"


class VideoIdFromLink(unittest.TestCase):
    def test_links_give_the_id(self):
        for link in [
            f"https://www.youtube.com/watch?v={ID}",
            f"https://www.youtube.com/watch?v={ID}&t=42s&list=RDabc",
            f"youtube.com/watch?v={ID}",
            f"https://youtu.be/{ID}?si=abc",
            f"https://m.youtube.com/watch?v={ID}",
            f"https://music.youtube.com/watch?v={ID}",
            f"https://www.youtube.com/shorts/{ID}",
            f"https://www.youtube.com/embed/{ID}",
            f"https://www.youtube.com/live/{ID}",
            ID,
        ]:
            with self.subTest(link=link):
                self.assertEqual(video_id_from_link(link), ID)

    def test_searches_and_other_links_give_none(self):
        for text in [
            "kaumbete by bien",
            "dancehallxx",  # an 11-letter lowercase word is a search
            f"https://example.com/watch?v={ID}",
            "https://www.youtube.com/watch?v=short",
            "https://www.youtube.com/@bien",
        ]:
            with self.subTest(text=text):
                self.assertIsNone(video_id_from_link(text))


class KeyNames(unittest.TestCase):
    def test_aliases_and_raw_names(self):
        self.assertEqual(key_name("ok"), "DPAD_CENTER")
        self.assertEqual(key_name("Pause"), "MEDIA_PLAY_PAUSE")
        self.assertEqual(key_name("home"), "HOME")


if __name__ == "__main__":
    unittest.main()
