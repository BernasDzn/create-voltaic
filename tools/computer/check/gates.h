// gates of a .net, each with a delay, driven by events
#include <cstdio>
#include <cstdlib>
#include <string>
#include <vector>
#include <map>
#include <fstream>
#include <sstream>
#include <queue>
using namespace std;
struct G { string t; int o=-1, qn=-1; vector<int> in; bool st=false; bool ck=false; };
struct Net { vector<G> g; map<string,vector<int>> port; map<string,int> num; vector<vector<int>> fan; vector<bool> v; vector<bool> want; long ev=0;
  int n(const string&s){ if(s=="-") return -1; auto it=num.find(s); if(it!=num.end()) return it->second; int k=num.size(); num[s]=k; return k; }
  void load(const char*f){ ifstream in(f); string l; n("gnd"); n("vcc"); while(getline(in,l)){ stringstream ss(l); G x; ss>>x.t; vector<string> w; string s; while(ss>>s) w.push_back(s); if(x.t=="IN"||x.t=="OUT"){ vector<int> p; for(size_t i=1;i<w.size();i++) p.push_back(n(w[i])); port[w[0]]=p; continue; }
      x.o=n(w[0]); if(x.t=="DFF"){ x.qn=n(w[1]); x.in={n(w[2]),n(w[3])}; } else for(size_t i=1;i<w.size();i++) x.in.push_back(n(w[i])); g.push_back(x);} 
    v.assign(num.size(),false); v[1]=true; want=v; fan.resize(num.size()); for(size_t i=0;i<g.size();i++) for(int k:g[i].in) fan[k].push_back(i);
    for(auto&x:g) x.st=rand()&1; }
  typedef pair<long,pair<int,int>> E; struct C{ bool operator()(const E&a,const E&b)const{return a.first>b.first;} };
  priority_queue<E,vector<E>,C> q; long t=0; vector<long> last;
  void later_(int n,bool x,int d){ if(n<0||want[n]==x) return; want[n]=x; q.push({t+d,{n,x}}); }
  void eval(int i){ G&x=g[i]; auto V=[&](int k){return (bool)v[x.in[k]];}; bool r; const string&T=x.t;
    if(T=="DFF"){ bool c=V(1); if(c&&!x.ck) x.st=V(0); x.ck=c; later_(x.o,x.st,4); later_(x.qn,!x.st,4); return; }
    if(T=="CG"){ if(!V(0)) x.st=V(1); later_(x.o,V(0)&&x.st,3); return; }
    if(T=="INV") r=!V(0); else if(T=="BUF") r=V(0); else if(T[0]=='N'&&T[1]=='D'){ r=true; for(size_t k=0;k<x.in.size();k++) r=r&&V(k); r=!r; } else if(T[0]=='N'){ r=false; for(size_t k=0;k<x.in.size();k++) r=r||V(k); r=!r; }
    else if(T=="AOI21") r=!((V(0)&&V(1))||V(2)); else if(T=="OAI21") r=!((V(0)||V(1))&&V(2)); else if(T=="AOI22") r=!((V(0)&&V(1))||(V(2)&&V(3))); else if(T=="OAI22") r=!((V(0)||V(1))&&(V(2)||V(3)));
    else if(T=="XOR2") r=V(0)!=V(1); else if(T=="XNR2") r=V(0)==V(1); else { fprintf(stderr,"gate %s\n",T.c_str()); exit(1);} later_(x.o,r,1); }
  void init(){ for(int k=0;k<3;k++){ for(size_t i=0;i<g.size();i++) eval(i); } run(); }
  void set(const string&p,unsigned x,int d=0){ auto&w=port[p]; if(w.empty()){fprintf(stderr,"port %s\n",p.c_str());exit(1);} for(size_t i=0;i<w.size();i++) later_(w[i],x>>i&1,d); }
  unsigned get(const string&p){ unsigned r=0; auto&w=port[p]; for(size_t i=0;i<w.size();i++) r|=(unsigned)v[w[i]]<<i; return r; }
  void step(){ E e=q.top(); q.pop(); t=e.first; int k=e.second.first; bool x=e.second.second; if(want[k]!=x||v[k]==x) return; v[k]=x; ev++; for(int i:fan[k]) eval(i); }
  void run(){ long n=0; while(!q.empty()&&n++<2000000) step(); if(!q.empty()){ fprintf(stderr,"rings\n"); exit(1);} }
};
