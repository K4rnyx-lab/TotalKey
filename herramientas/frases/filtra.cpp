// filtra: líneas crudas -> "clase\tlínea"; clase 2 muy hablada, 1 hablada, 0 resto (solo con argumento "todo")
#include <bits/stdc++.h>
using namespace std;
static int baja(int c){ if(c<128) return tolower(c); if(c>=0xC0&&c<=0xDE&&c!=0xD7) return c+32; return c;}
static bool letra(int c){return (c<128&&isalpha(c))||(c>=0xC0&&c<=0xFF&&c!=0xD7&&c!=0xF7);}
static void u8(string&s,int c){ if(c<128)s+=c; else{s+=char(0xC0|c>>6);s+=char(0x80|(c&63));}}
int main(int n,char**a){ios::sync_with_stdio(0);cin.tie(0);unordered_map<string,float>r;{ifstream f("razon.tsv");string w;float x;while(f>>w>>x)r[w]=x;}
bool todo=n>1;set<string> esp={"de","la","que","el","en","y","a","los","no","se","un","una","es","por","con","para","su","lo","como","más","pero","sus","le","ya","me","mi","si"};
unordered_set<size_t> v;v.reserve(30000000);string l;
while(getline(cin,l)){if(l.size()<9||l.size()>280)continue;while(!l.empty()&&(l.back()==' '||l.back()=='"'||l.back()=='\r'))l.pop_back();if(l.empty())continue;
 char u=l.back();bool f=u=='.'||u=='?'||u=='!';if(!f)continue;
 string w;int k=0,e=0,raro=0;float s=0;
 for(size_t i=0;i<=l.size();){int c=' ';if(i<l.size()){unsigned char b=l[i];if(b<128){c=b;i++;}else if((b>>5)==6&&i+1<l.size()){c=(b&31)<<6|(l[i+1]&63);i+=2;}else{int m=(b>>4)==14?3:4;c=0x2000;i+=m;raro++;}}else i++;
  if(letra(c))u8(w,baja(c));else{if(strchr("@#/\\|_<>{}[]=+*~^",c<128?c:'a'))raro+=9;if(isdigit(c<128?c:'a'))raro++;if(!w.empty()){k++;e+=esp.count(w);auto it=r.find(w);s+=it==r.end()?-3:it->second;w.clear();}}}
 if(raro>4||k<3||k>45||e<k*.15)continue;s/=k;int c=s>.55?2:s>.1?1:0;if(!c&&!todo)continue;
 if(!v.insert(hash<string>()(l)).second)continue;cout<<c<<'\t'<<l<<'\n';}}
