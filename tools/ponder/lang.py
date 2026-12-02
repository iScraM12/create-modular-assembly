# Create: Modular Assembly - copies the Ponder scene texts from MAPonderScenes.java into the lang file.
# Written with the help of Claude, an AI assistant by Anthropic.
# Ponder shows scene texts from the lang file (create_modular_assembly.ponder.<scene>.header / text_N, numbered in the
# order the scene shows them); the English text lives in the scene code. Run after changing a scene:
#   python3 tools/ponder/lang.py
import json, os, re, collections

ROOT = os.path.join(os.path.dirname(os.path.abspath(__file__)), '..', '..')
SCENES = os.path.join(ROOT, 'src/main/java/io/github/iscram12/modularassembly/client/ponder/MAPonderScenes.java')
LANG = os.path.join(ROOT, 'src/main/resources/assets/create_modular_assembly/lang/en_us.json')
PREFIX = 'create_modular_assembly.ponder.'

source = open(SCENES, encoding='utf-8').read()
string = r'"((?:[^"\\]|\\.)*)"'
entries = collections.OrderedDict()
scene, count = None, 0
for match in re.finditer(r'scene\.title\(' + string + r',\s*' + string + r'\)|\.text\(' + string + r'\)', source):
    if match.group(1) is not None:
        scene, count = match.group(1), 0
        entries[f'{PREFIX}{scene}.header'] = match.group(2)
    else:
        count += 1
        entries[f'{PREFIX}{scene}.text_{count}'] = match.group(3).encode().decode('unicode_escape')

lang = json.load(open(LANG, encoding='utf-8'), object_pairs_hook=collections.OrderedDict)
for key in [k for k in lang if k.startswith(PREFIX)]:
    del lang[key]
lang.update(entries)
with open(LANG, 'w', encoding='utf-8') as f:
    f.write(json.dumps(lang, indent=2, ensure_ascii=False) + '\n')
print(f'{len(entries)} Ponder entries written')
