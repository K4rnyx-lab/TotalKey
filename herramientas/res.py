import glob,re
for f in glob.glob('/home/user/totalkey/app/build/test-results/testDebugUnitTest/*.xml'):
    s=open(f).read(); m=re.search(r'<testsuite name="([^"]+)" tests="(\d+)" skipped="(\d+)" failures="(\d+)" errors="(\d+)"',s); print(m.groups())
    for x in re.finditer(r'<testcase name="([^"]+)"[^>]*>\s*<failure message="([^"]{0,350})',s): print('   ',x[1],x[2])
