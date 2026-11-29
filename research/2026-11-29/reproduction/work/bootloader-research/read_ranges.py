"""Print numbered local source ranges without smali debug-line noise."""
from pathlib import Path
import sys
path = Path(sys.argv[1])
lines = path.read_text(encoding='utf-8').splitlines()
for spec in sys.argv[2:]:
    start, end = map(int, spec.split(':'))
    print(f'{path} [{start}:{end}]')
    for i in range(start-1, min(end,len(lines))):
        value = lines[i].strip()
        if value and not value.startswith('.line'):
            print(f'{i+1}: {value}')
