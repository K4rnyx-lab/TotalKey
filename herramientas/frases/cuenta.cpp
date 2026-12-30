// cuenta lex.tsv salida corpus:peso...   -> modelo de 1, 2 y 3 palabras
// Kneser-Ney interpolado sencillo (descuento absoluto) y poda; salida binaria para TotalKey.
#include <bits/stdc++.h>
using namespace std;typedef uint64_t U;typedef uint32_t u;
static int baja(int c){ if(c<128) return tolower(c); if(c>=0xC0&&c<=0xDE&&c!=0xD7) return c+32; return c;}
static bool letra(int c){return (c<128&&isalpha(c))||(c>=0xC0&&c<=0xFF&&c!=0xD7&&c!=0xF7);}
static void u8(string&s,int c){ if(c<128)s+=c; else{s+=char(0xC0|c>>6);s+=char(0x80|(c&63));}}
struct Tab{vector<U>k;vector<float>v;size_t n=0,m;Tab(int b){m=(1ull<<b)-1;k.assign(m+1,0);v.assign(m+1,0);}
 void mas(U x,float p){size_t h=(x*0x9E3779B97F4A7C15ull)>>20&m;while(k[h]&&k[h]!=x)h=(h+1)&m;if(!k[h]){k[h]=x;n++;if(n>m*0.9){fprintf(stderr,"lleno\n");exit(1);}}v[h]+=p;}};
int main(int n,char**a){ios::sync_with_stdio(0);unordered_map<string,u>id;vector<string>voc;
 {ifstream f(a[1]);string l;while(getline(f,l)){string w=l.substr(0,l.find('\t'));id[w]=voc.size()+2;voc.push_back(w);}}
 // 0 fuera de vocabulario, 1 principio de frase
 vector<double>uni(voc.size()+2,0);Tab B(26),T(28);
 for(int q=3;q<n;q++){string ar=a[q];float peso=stof(ar.substr(ar.rfind(':')+1));ar=ar.substr(0,ar.rfind(':'));
  bool cl=ar[0]=='+';if(cl)ar=ar.substr(1);ifstream f(ar);string l,w;
  while(getline(f,l)){float p=peso;size_t i=0;if(cl){p=l[0]=='2'?peso*3:peso;i=2;}
   u p1=1,p2=0;bool sep=false;w.clear();
   for(;i<=l.size();){int c=' ';if(i<l.size()){unsigned char b=l[i];if(b<128){c=b;i++;}else if((b>>5)==6&&i+1<l.size()){c=(b&31)<<6|(l[i+1]&63);i+=2;}else{i+=(b>>4)==14?3:4;c='|';}}else i++;
    if(letra(c)){u8(w,baja(c));continue;}
    if(!w.empty()){auto it=id.find(w);u x=it==id.end()?0:it->second;w.clear();
     if(x){uni[x]+=p;if(p1){B.mas((U)p1<<32|x,p);if(p2)T.mas((U)p2<<42|(U)p1<<21|x,p);}}
     p2=p1;p1=x;}
    if(c=='.'||c=='?'||c=='!'||c==0xBF||c==0xA1){p1=1;p2=0;}else if(c!=' '&&c!='-'&&c!='\''&&c!='"'&&c!=0xAB&&c!=0xBB){p1=0;p2=0;}}}
  fprintf(stderr,"%s bigramas %zu trigramas %zu\n",ar.c_str(),B.n,T.n);}
 string s=a[2];ofstream fu(s+".uni"),fb(s+".bi",ios::binary),ft(s+".tri",ios::binary);
 for(size_t i=2;i<uni.size();i++)fu<<voc[i-2]<<'\t'<<uni[i]<<'\n';
 auto saca=[&](Tab&t,ofstream&o,float min){for(size_t i=0;i<=t.m;i++)if(t.k[i]&&t.v[i]>=min){o.write((char*)&t.k[i],8);o.write((char*)&t.v[i],4);}};
 saca(B,fb,2);saca(T,ft,3);}
