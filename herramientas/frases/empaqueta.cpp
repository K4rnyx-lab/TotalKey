// empaqueta lex.tsv pre salida pesoSub minBi minTri evals...
#include <bits/stdc++.h>
using namespace std;typedef uint64_t U;typedef uint32_t u;typedef uint8_t b8;
static const float PASO=12.f; // unidades por bit de información
static b8 cod(double p){double x=-log2(max(p,1e-30))*PASO;return (b8)min(255.,max(0.,round(x)));}   // hasta 21 bits
struct E{U k;float v;};
static vector<E> lee(string f,float mi){ifstream i(f,ios::binary);vector<E>r;char b[12];while(i.read(b,12)){E e;memcpy(&e.k,b,8);memcpy(&e.v,b+8,4);if(e.v>=mi)r.push_back(e);}sort(r.begin(),r.end(),[](const E&a,const E&b){return a.k<b.k;});return r;}
int main(int n,char**a){float pSub=stof(a[4]),mB=stof(a[5]),mT=stof(a[6]);
 vector<string>w(2),fo(2);vector<double>c(2,0);unordered_map<string,u>id;
 {ifstream f(a[1]);string l;while(getline(f,l)){stringstream s(l);string x,y,sb,p,vj;getline(s,x,'\t');getline(s,y,'\t');getline(s,sb,'\t');getline(s,p,'\t');getline(s,vj,'\t');id[x]=w.size();w.push_back(x);fo.push_back(y);c.push_back(stof(sb)*pSub);}}
 {ifstream f(string(a[2])+".uni");string l;while(getline(f,l)){size_t t=l.find('\t');c[id[l.substr(0,t)]]+=stod(l.substr(t+1));}}
 u V=w.size();double N=0;for(u i=2;i<V;i++)N+=(c[i]+=.3);vector<double>p1(V,0);for(u i=2;i<V;i++)p1[i]=c[i]/N;
 auto B=lee(string(a[2])+".bi",2);auto T=lee(string(a[2])+".tri",3);
 const double D=1.0,D3=1.0;
 // totales con todo lo contado; lo podado pasa al nivel de abajo
 vector<double>tot(V,0);for(auto&e:B)tot[e.k>>32]+=e.v; 
 vector<E>K;for(auto&e:B)if(e.v>=mB)K.push_back(e);
 vector<u>of(V+1,0);for(auto&e:K)of[(e.k>>32)+1]++;for(u i=0;i<V;i++)of[i+1]+=of[i];
 vector<float>pb(K.size()),bo1(V,1);
 for(u v=0;v<V;v++){double m=0,q=0;for(u i=of[v];i<of[v+1];i++){m+=max(0.,K[i].v-D);q+=p1[(u)K[i].k];}double t=tot[v]+3;double lam=1-m/t;
   for(u i=of[v];i<of[v+1];i++)pb[i]=max(0.,K[i].v-D)/t+lam*p1[(u)K[i].k];bo1[v]=lam;}
 auto busca=[&](u v,u x)->long{u lo=of[v],hi=of[v+1];while(lo<hi){u m=(lo+hi)/2;if((u)K[m].k<x)lo=m+1;else hi=m;}return lo<of[v+1]&&(u)K[lo].k==x?(long)lo:-1L;};
 // trigramas: solo si su contexto sigue en los bigramas
 vector<u>ot(K.size()+1,0);vector<u>tw;vector<float>tp,bo2(K.size(),1);
 {size_t i=0;vector<pair<long,pair<size_t,size_t>>>g;
  while(i<T.size()){size_t j=i;U ctx=T[i].k>>21;while(j<T.size()&&T[j].k>>21==ctx)j++;long k=busca(ctx>>21,ctx&0x1FFFFF);if(k>=0)g.push_back({k,{i,j}});i=j;}
  sort(g.begin(),g.end());size_t gi=0;
  for(size_t k=0;k<K.size();k++){ot[k]=tw.size();if(gi<g.size()&&g[gi].first==(long)k){auto r=g[gi++].second;u v=(u)K[k].k;double t=K[k].v+2;
    vector<E>x;for(size_t q=r.first;q<r.second;q++)if(T[q].v>=mT)x.push_back(T[q]);if(x.size()>255){sort(x.begin(),x.end(),[](const E&a,const E&b){return a.v>b.v;});x.resize(255);sort(x.begin(),x.end(),[](const E&a,const E&b){return a.k<b.k;});}
    double m=0;for(auto&e:x)m+=max(0.,e.v-D3);double lam=max(.02,1-m/t);vector<float>pp;vector<u>ww;
    for(auto&e:x){u y=e.k&0x1FFFFF;long q=busca(v,y);double inf=q>=0?pb[q]:bo1[v]*p1[y];double p=max(0.,e.v-D3)/t+lam*inf;tw.push_back(y);tp.push_back(p);}
    if(x.size())bo2[k]=lam;}}
  ot[K.size()]=tw.size();}
 // salida
 string o;auto i4=[&](u x){for(int k=0;k<4;k++)o+=char(x>>(8*k));};auto al=[&]{while(o.size()%4)o+='\0';};
 o="TKC1";i4(V);i4(K.size());i4(tw.size());
 {string s;vector<u>q;for(u i=0;i<V;i++){q.push_back(s.size());s+=w[i];if(fo[i]!=w[i]){s+='\t';s+=fo[i];}}q.push_back(s.size());i4(s.size());for(u x:q)i4(x);o+=s;al();}
 for(u i=0;i<V;i++)o+=char(i<2?255:cod(p1[i]));al();
 for(u i=0;i<V;i++)o+=char(cod(bo1[i]));al();
 for(u x:of)i4(x);
 for(auto&e:K){u x=e.k;o+=char(x);o+=char(x>>8);o+=char(x>>16);}al();
 for(float p:pb)o+=char(cod(p));al();
 for(float p:bo2)o+=char(cod(p));al();
 for(size_t k=0;k<K.size();k++)o+=char(ot[k+1]-ot[k]);al();
 for(size_t k=0;k<K.size();k+=32)i4(ot[k]);
 for(u x:tw){o+=char(x);o+=char(x>>8);o+=char(x>>16);}al();
 for(float p:tp)o+=char(cod(p));al();
 ofstream(a[3],ios::binary)<<o;
 printf("vocab %u bi %zu tri %zu  %.1f MB |",V,K.size(),tw.size(),o.size()/1e6);
 // prueba: la siguiente palabra entre tres, y perplejidad
 vector<u>top;for(u i=2;i<V;i++)top.push_back(i);partial_sort(top.begin(),top.begin()+30,top.end(),[&](u x,u y){return p1[x]>p1[y];});top.resize(30);
 for(int q=7;q<n;q++){ifstream f(a[q]);string l;double H=0;long k=0,t3=0,t1=0;while(getline(f,l)){string z;u p2=0,pr=1;l+=' ';
   for(size_t i=0;i<l.size();i++){unsigned char ch=l[i];if(isalpha(ch)||ch==0xC3){if(ch==0xC3){z+=ch;unsigned char d=l[++i];if(d>=0x80&&d<=0x9E)d+=32;z+=d;}else z+=tolower(ch);continue;}
    if(!z.empty()){auto it=id.find(z);z.clear();u x=it==id.end()?0:it->second;if(x){long c2=p2||pr==1?-1:-1;c2=p2&&pr?busca(p2,pr):-1;
      map<u,double>m;for(u y:top)m[y]=bo1[pr]*p1[y];if(pr)for(u i2=of[pr];i2<of[pr+1];i2++)m[(u)K[i2].k]=pb[i2];
      double lam=1;if(c2>=0){lam=bo2[c2];for(auto&e:m)e.second*=lam;for(u i3=ot[c2];i3<ot[c2+1];i3++)m[tw[i3]]=tp[i3];}
      double px=m.count(x)?m[x]:lam*(pr?bo1[pr]:1)*p1[x];int mej=0;for(auto&e:m)if(e.second>px)mej++;k++;H-=log2(px);if(mej<3)t3++;if(mej<1)t1++;}
     p2=pr;pr=x;}
    if(strchr(".?!",ch)&&ch){pr=1;p2=0;}else if(ch!=' '){pr=0;p2=0;}}}
  printf(" %s: %.2f bits, 1.ª %.1f%%, 3 %.1f%% |",strrchr(a[q],'/')+1,H/k,100.*t1/k,100.*t3/k);}
 puts("");}
