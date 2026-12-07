import xml.etree.ElementTree as ET

r = ET.parse('app/build/reports/lint-results-release.xml').getroot()
issues = list(r.iter('issue'))
print('total issues:', len(issues))
sev = {}
for i in issues:
    sev[i.get('severity')] = sev.get(i.get('severity'), 0) + 1
print('by severity:', sev)
for i in issues:
    loc = i.find('location')
    f = loc.get('file').split('/')[-1] if loc is not None else ''
    line = loc.get('line') if loc is not None else ''
    print(f"[{i.get('severity')}] {i.get('id')}: {(i.get('message') or '')[:120]} @ {f}:{line}")
