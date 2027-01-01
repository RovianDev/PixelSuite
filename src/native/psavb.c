// psavb: is this image the original one the phone's verified boot vouches for?
//   psavb <vbmeta image or partition> <partition name> <image or partition> [like <rooted image>]
//   psavb list <vbmeta image, or a partition image with an AVB footer>
// Prints "ok <how>", "mismatch ..." or "error: ..." and exits 0 only for ok.
// Two ways an image is vouched for, tried in this order:
//   1. vbmeta holds a hash descriptor for the partition: digest = hash(salt + image[0:size]).
//   2. vbmeta chains to the partition with a public key: the image carries its own AVB footer, signed with
//      that same key, whose hash descriptor matches the image.
//   With "like <rooted image>" after the image, it must also be the original of that very image: a rooted image
//   keeps the footer of the original it was made from, and the two footers must name the same digest. Originals
//   of other builds are signed with the same key, so this is what ties the image to this build.
#include <stdio.h>
#include <stdlib.h>
#include <string.h>
#include <stdint.h>
#include <fcntl.h>
#include <unistd.h>
#include <sys/stat.h>
#include <sys/ioctl.h>

typedef uint8_t u8; typedef uint32_t u32; typedef uint64_t u64;

/* sha256 */
static const u32 K2[64]={0x428a2f98,0x71374491,0xb5c0fbcf,0xe9b5dba5,0x3956c25b,0x59f111f1,0x923f82a4,0xab1c5ed5,0xd807aa98,0x12835b01,0x243185be,0x550c7dc3,0x72be5d74,0x80deb1fe,0x9bdc06a7,0xc19bf174,0xe49b69c1,0xefbe4786,0x0fc19dc6,0x240ca1cc,0x2de92c6f,0x4a7484aa,0x5cb0a9dc,0x76f988da,0x983e5152,0xa831c66d,0xb00327c8,0xbf597fc7,0xc6e00bf3,0xd5a79147,0x06ca6351,0x14292967,0x27b70a85,0x2e1b2138,0x4d2c6dfc,0x53380d13,0x650a7354,0x766a0abb,0x81c2c92e,0x92722c85,0xa2bfe8a1,0xa81a664b,0xc24b8b70,0xc76c51a3,0xd192e819,0xd6990624,0xf40e3585,0x106aa070,0x19a4c116,0x1e376c08,0x2748774c,0x34b0bcb5,0x391c0cb3,0x4ed8aa4a,0x5b9cca4f,0x682e6ff3,0x748f82ee,0x78a5636f,0x84c87814,0x8cc70208,0x90befffa,0xa4506ceb,0xbef9a3f7,0xc67178f2};
static const u64 K5[80]={0x428a2f98d728ae22ULL,0x7137449123ef65cdULL,0xb5c0fbcfec4d3b2fULL,0xe9b5dba58189dbbcULL,0x3956c25bf348b538ULL,0x59f111f1b605d019ULL,0x923f82a4af194f9bULL,0xab1c5ed5da6d8118ULL,0xd807aa98a3030242ULL,0x12835b0145706fbeULL,0x243185be4ee4b28cULL,0x550c7dc3d5ffb4e2ULL,0x72be5d74f27b896fULL,0x80deb1fe3b1696b1ULL,0x9bdc06a725c71235ULL,0xc19bf174cf692694ULL,0xe49b69c19ef14ad2ULL,0xefbe4786384f25e3ULL,0x0fc19dc68b8cd5b5ULL,0x240ca1cc77ac9c65ULL,0x2de92c6f592b0275ULL,0x4a7484aa6ea6e483ULL,0x5cb0a9dcbd41fbd4ULL,0x76f988da831153b5ULL,0x983e5152ee66dfabULL,0xa831c66d2db43210ULL,0xb00327c898fb213fULL,0xbf597fc7beef0ee4ULL,0xc6e00bf33da88fc2ULL,0xd5a79147930aa725ULL,0x06ca6351e003826fULL,0x142929670a0e6e70ULL,0x27b70a8546d22ffcULL,0x2e1b21385c26c926ULL,0x4d2c6dfc5ac42aedULL,0x53380d139d95b3dfULL,0x650a73548baf63deULL,0x766a0abb3c77b2a8ULL,0x81c2c92e47edaee6ULL,0x92722c851482353bULL,0xa2bfe8a14cf10364ULL,0xa81a664bbc423001ULL,0xc24b8b70d0f89791ULL,0xc76c51a30654be30ULL,0xd192e819d6ef5218ULL,0xd69906245565a910ULL,0xf40e35855771202aULL,0x106aa07032bbd1b8ULL,0x19a4c116b8d2d0c8ULL,0x1e376c085141ab53ULL,0x2748774cdf8eeb99ULL,0x34b0bcb5e19b48a8ULL,0x391c0cb3c5c95a63ULL,0x4ed8aa4ae3418acbULL,0x5b9cca4f7763e373ULL,0x682e6ff3d6b2b8a3ULL,0x748f82ee5defb2fcULL,0x78a5636f43172f60ULL,0x84c87814a1f0ab72ULL,0x8cc702081a6439ecULL,0x90befffa23631e28ULL,0xa4506cebde82bde9ULL,0xbef9a3f7b2c67915ULL,0xc67178f2e372532bULL,0xca273eceea26619cULL,0xd186b8c721c0c207ULL,0xeada7dd6cde0eb1eULL,0xf57d4f7fee6ed178ULL,0x06f067aa72176fbaULL,0x0a637dc5a2c898a6ULL,0x113f9804bef90daeULL,0x1b710b35131c471bULL,0x28db77f523047d84ULL,0x32caab7b40c72493ULL,0x3c9ebe0a15c9bebcULL,0x431d67c49c100d4cULL,0x4cc5d4becb3e42b6ULL,0x597f299cfc657e2aULL,0x5fcb6fab3ad6faecULL,0x6c44198c4a475817ULL};
#define R32(x,c) (((x)>>(c))|((x)<<(32-(c))))
#define R64(x,c) (((x)>>(c))|((x)<<(64-(c))))
typedef struct { int wide; u32 h[8]; u64 H[8]; u8 buf[128]; u64 len; u32 n; } S;
static void blk2(S *s,const u8 *p){ u32 w[64],a,b,c,d,e,f,g,h,t1,t2; int i; for(i=0;i<16;i++) w[i]=(u32)p[4*i]<<24|(u32)p[4*i+1]<<16|(u32)p[4*i+2]<<8|p[4*i+3];
 for(;i<64;i++){u32 s0=R32(w[i-15],7)^R32(w[i-15],18)^(w[i-15]>>3),s1=R32(w[i-2],17)^R32(w[i-2],19)^(w[i-2]>>10);w[i]=w[i-16]+s0+w[i-7]+s1;}
 a=s->h[0];b=s->h[1];c=s->h[2];d=s->h[3];e=s->h[4];f=s->h[5];g=s->h[6];h=s->h[7];
 for(i=0;i<64;i++){t1=h+(R32(e,6)^R32(e,11)^R32(e,25))+((e&f)^(~e&g))+K2[i]+w[i];t2=(R32(a,2)^R32(a,13)^R32(a,22))+((a&b)^(a&c)^(b&c));h=g;g=f;f=e;e=d+t1;d=c;c=b;b=a;a=t1+t2;}
 s->h[0]+=a;s->h[1]+=b;s->h[2]+=c;s->h[3]+=d;s->h[4]+=e;s->h[5]+=f;s->h[6]+=g;s->h[7]+=h; }
static void blk5(S *s,const u8 *p){ u64 w[80],a,b,c,d,e,f,g,h,t1,t2; int i,j; for(i=0;i<16;i++){ w[i]=0; for(j=0;j<8;j++) w[i]=w[i]<<8|p[8*i+j]; }
 for(;i<80;i++){u64 s0=R64(w[i-15],1)^R64(w[i-15],8)^(w[i-15]>>7),s1=R64(w[i-2],19)^R64(w[i-2],61)^(w[i-2]>>6);w[i]=w[i-16]+s0+w[i-7]+s1;}
 a=s->H[0];b=s->H[1];c=s->H[2];d=s->H[3];e=s->H[4];f=s->H[5];g=s->H[6];h=s->H[7];
 for(i=0;i<80;i++){t1=h+(R64(e,14)^R64(e,18)^R64(e,41))+((e&f)^(~e&g))+K5[i]+w[i];t2=(R64(a,28)^R64(a,34)^R64(a,39))+((a&b)^(a&c)^(b&c));h=g;g=f;f=e;e=d+t1;d=c;c=b;b=a;a=t1+t2;}
 s->H[0]+=a;s->H[1]+=b;s->H[2]+=c;s->H[3]+=d;s->H[4]+=e;s->H[5]+=f;s->H[6]+=g;s->H[7]+=h; }
static void init(S *s,int wide){ static const u32 iv[8]={0x6a09e667,0xbb67ae85,0x3c6ef372,0xa54ff53a,0x510e527f,0x9b05688c,0x1f83d9ab,0x5be0cd19};
 static const u64 IV[8]={0x6a09e667f3bcc908ULL,0xbb67ae8584caa73bULL,0x3c6ef372fe94f82bULL,0xa54ff53a5f1d36f1ULL,0x510e527fade682d1ULL,0x9b05688c2b3e6c1fULL,0x1f83d9abfb41bd6bULL,0x5be0cd19137e2179ULL};
 s->wide=wide; memcpy(s->h,iv,sizeof iv); memcpy(s->H,IV,sizeof IV); s->len=0; s->n=0; }
static void upd(S *s,const u8 *p,size_t l){ u32 bs=s->wide?128:64; while(l){ size_t take=bs-s->n; if(take>l) take=l; memcpy(s->buf+s->n,p,take); s->n+=take; s->len+=take; p+=take; l-=take;
  if(s->n==bs){ if(s->wide) blk5(s,s->buf); else blk2(s,s->buf); s->n=0; } } }
static int fin(S *s,u8 *out){ u64 bits=s->len*8; u32 bs=s->wide?128:64, lenb=s->wide?16:8; u8 pad[256]; size_t n=0; int i;
 pad[n++]=0x80; while((s->n+n)%bs!=bs-lenb) pad[n++]=0; if(s->wide){ for(i=0;i<8;i++) pad[n++]=0; } for(i=7;i>=0;i--) pad[n++]=(u8)(bits>>(8*i));
 upd(s,pad,n);
 if(s->wide){ for(i=0;i<8;i++){ int j; for(j=0;j<8;j++) out[8*i+j]=(u8)(s->H[i]>>(56-8*j)); } return 64; }
 for(i=0;i<8;i++){ out[4*i]=s->h[i]>>24; out[4*i+1]=s->h[i]>>16; out[4*i+2]=s->h[i]>>8; out[4*i+3]=s->h[i]; } return 32; }

static u64 be64(const u8 *p){ u64 v=0; int i; for(i=0;i<8;i++) v=v<<8|p[i]; return v; }
static u32 be32(const u8 *p){ return (u32)p[0]<<24|(u32)p[1]<<16|(u32)p[2]<<8|p[3]; }
static void hex(const u8 *d,int n){ int i; for(i=0;i<n;i++) printf("%02x",d[i]); }
static int readall(int fd,u8 *b,size_t n){ size_t got=0; while(got<n){ ssize_t r=read(fd,b+got,n-got); if(r<=0) break; got+=r; } return (int)got; }
static u64 size_of(int fd){ struct stat st; u64 sz=0; if(!fstat(fd,&st) && S_ISREG(st.st_mode)) return (u64)st.st_size;
 if(ioctl(fd,0x80081272 /* BLKGETSIZE64 */,&sz)==0 && sz) return sz; off_t e=lseek(fd,0,SEEK_END); return e<0?0:(u64)e; }

typedef struct { u8 *b; u64 n; } Blob;          /* one vbmeta blob: header + authentication + auxiliary */
#define MAXV (1<<20)
static int blob_ok(const u8 *b,u64 n){ if(n<256||memcmp(b,"AVB0",4)) return 0; u64 auth=be64(b+12),aux=be64(b+20); return auth<MAXV && aux<MAXV && 256+auth+aux<=n; }
static int load_vbmeta(const char *path,Blob *v){ int fd=open(path,O_RDONLY); if(fd<0) return -1; v->b=malloc(MAXV); v->n=readall(fd,v->b,MAXV); close(fd); return blob_ok(v->b,v->n)?0:-2; }
/* the vbmeta blob a partition image carries in its footer (last 64 bytes: "AVBf") */
static int load_footer(const char *path,Blob *v,u64 *orig){ int fd=open(path,O_RDONLY); if(fd<0) return -1; u64 sz=size_of(fd); u8 f[64];
 if(sz<64||lseek(fd,(off_t)(sz-64),SEEK_SET)<0||readall(fd,f,64)!=64||memcmp(f,"AVBf",4)){ close(fd); return -3; }
 u64 o=be64(f+12),off=be64(f+20),len=be64(f+28); if(len<256||len>MAXV||off+len>sz){ close(fd); return -3; }
 v->b=malloc(len); v->n=len; if(lseek(fd,(off_t)off,SEEK_SET)<0||readall(fd,v->b,len)!=(int)len){ close(fd); return -3; } close(fd); if(orig) *orig=o; return blob_ok(v->b,v->n)?0:-2; }
static const u8 *pubkey(const Blob *v,u64 *len){ u64 auth=be64(v->b+12),aux=be64(v->b+20),ko=be64(v->b+64),kl=be64(v->b+72); if(!kl||ko+kl>aux) return 0; *len=kl; return v->b+256+auth+ko; }
/* walk descriptors: tag 2 = hash, tag 4 = chain. Returns the body of the one named `want` with that tag. */
static const u8 *find(const Blob *v,u64 tag,const char *want,u64 *nb_out){ u64 auth=be64(v->b+12),aux=be64(v->b+20),doff=be64(v->b+96),dsz=be64(v->b+104);
 if(doff+dsz>aux) return 0; u64 p=256+auth+doff,end=p+dsz; size_t wl=strlen(want);
 while(p+16<=end){ u64 t=be64(v->b+p),nb=be64(v->b+p+8); const u8 *b=v->b+p+16; if(p+16+nb>end) break;
  if(t==tag){ u32 pnl; const u8 *name; if(tag==2&&nb>=116){ pnl=be32(b+40); name=b+116; } else if(tag==4&&nb>=76){ pnl=be32(b+4); name=b+76; } else { p+=16+nb; continue; }
   if(pnl==wl&&(u64)(name-b)+pnl<=nb&&!memcmp(name,want,wl)){ if(nb_out) *nb_out=nb; return b; } }
  p+=16+nb; }
 return 0; }
/* does the image match this hash descriptor? 0 ok, 1 mismatch, 2 error */
static int check_hash(const u8 *b,u64 nb,const char *image,u8 *got,int *gl,const u8 **want){ u64 isz=be64(b); u32 pnl=be32(b+40),sl=be32(b+44),dl=be32(b+48); int wide;
 if(116+(u64)pnl+sl+dl>nb) return 2; if(!strncmp((const char*)b+8,"sha256",32)&&dl==32) wide=0; else if(!strncmp((const char*)b+8,"sha512",32)&&dl==64) wide=1; else return 2;
 const u8 *salt=b+116+pnl,*dig=salt+sl; int f=open(image,O_RDONLY); if(f<0) return 2; S s; init(&s,wide); upd(&s,salt,sl);
 static u8 buf[1<<20]; u64 left=isz; while(left){ size_t w=left>sizeof buf?sizeof buf:(size_t)left; int r=readall(f,buf,w); if(r<=0) break; upd(&s,buf,r); left-=r; } close(f);
 if(left) return 2; *gl=fin(&s,got); *want=dig; return memcmp(got,dig,dl)?1:0; }

static void list(const Blob *v,const char *what){ u64 auth=be64(v->b+12),aux=be64(v->b+20),doff=be64(v->b+96),dsz=be64(v->b+104),kl=0; const u8 *k=pubkey(v,&kl);
 printf("%s: algorithm %u, key %llu bytes",what,be32(v->b+28),(unsigned long long)kl); if(k){ S s; u8 d[64]; init(&s,0); upd(&s,k,kl); fin(&s,d); printf(" (sha256 "); hex(d,8); printf(")"); } printf("\n");
 if(doff+dsz>aux) return; u64 p=256+auth+doff,end=p+dsz;
 while(p+16<=end){ u64 t=be64(v->b+p),nb=be64(v->b+p+8); const u8 *b=v->b+p+16; if(p+16+nb>end) break;
  if(t==2&&nb>=116){ u32 pnl=be32(b+40); printf("  hash   %.*s  %.32s  size %llu  digest %u bytes\n",(int)pnl,b+116,b+8,(unsigned long long)be64(b),be32(b+48)); }
  else if(t==4&&nb>=76){ u32 pnl=be32(b+4),pkl=be32(b+8); S s; u8 d[64]; init(&s,0); upd(&s,b+76+pnl,pkl); fin(&s,d); printf("  chain  %.*s  key %u bytes (sha256 ",(int)pnl,b+76,pkl); hex(d,8); printf(")\n"); }
  else if(t==1&&nb>=164){ u32 pnl=be32(b+88); printf("  tree   %.*s\n",(int)pnl,b+164); }
  else printf("  other  tag %llu\n",(unsigned long long)t);
  p+=16+nb; } }

int main(int argc,char **argv){
 if(argc==3&&!strcmp(argv[1],"list")){ Blob v; u64 o=0; int r=load_vbmeta(argv[2],&v);
  if(r==0){ list(&v,"vbmeta"); return 0; } r=load_footer(argv[2],&v,&o); if(r==0){ printf("footer: original size %llu\n",(unsigned long long)o); list(&v,"footer vbmeta"); return 0; }
  printf("error: no vbmeta and no AVB footer\n"); return 2; }
 if(argc<4){ printf("usage: psavb <vbmeta> <partition> <image> [like <rooted image>] | psavb list <file>\n"); return 2; }
 Blob vb; int r=load_vbmeta(argv[1],&vb); if(r==-1){ printf("error: can't open vbmeta\n"); return 2; } if(r){ printf("error: not a vbmeta image\n"); return 2; }
 const char *part=argv[2],*image=argv[3],*like=argc>5&&!strcmp(argv[4],"like")?argv[5]:0; u8 got[64]; int gl=0; const u8 *want=0; u64 nb=0;
 const u8 *h=find(&vb,2,part,&nb);
 if(h){ r=check_hash(h,nb,image,got,&gl,&want); if(r==0){ printf("ok vbmeta-hash "); hex(got,gl); printf("\n"); return 0; }
  if(r==1){ printf("mismatch want "); hex(want,gl); printf(" got "); hex(got,gl); printf("\n"); return 1; } printf("error: can't check the %s hash\n",part); return 2; }
 u64 cnb=0; const u8 *c=find(&vb,4,part,&cnb);
 if(!c){ printf("error: no %s hash or chain in vbmeta\n",part); return 2; }
 Blob fv; u64 orig=0; int fr=load_footer(image,&fv,&orig);
 if(fr){ printf(fr==-1?"error: can't open image\n":"mismatch no AVB footer on the image\n"); return fr==-1?2:1; }
 const u8 *fh=find(&fv,2,part,&nb); if(!fh){ printf("mismatch the image's footer has no %s hash\n",part); return 1; }
 r=check_hash(fh,nb,image,got,&gl,&want); if(r==2){ printf("error: can't check the footer hash\n"); return 2; }
 if(r==1){ printf("mismatch footer want "); hex(want,gl); printf(" got "); hex(got,gl); printf("\n"); return 1; }
 u32 pnl=be32(c+4),pkl=be32(c+8); u64 kl=0; const u8 *k=pubkey(&fv,&kl);
 if(76+(u64)pnl+pkl>cnb||!k||kl!=pkl||memcmp(k,c+76+pnl,pkl)){ printf("mismatch the image is signed with another key than vbmeta chains to\n"); return 1; }
 if(like){ Blob lv; u64 lo=0,lnb=0; if(load_footer(like,&lv,&lo)==0){ const u8 *lh=find(&lv,2,part,&lnb);
   if(lh){ u32 lp=be32(lh+40),ls=be32(lh+44),ld=be32(lh+48); if(116+(u64)lp+ls+ld<=lnb&&((int)ld!=gl||memcmp(lh+116+lp+ls,got,gl))){ printf("mismatch it is the original of another build, want "); hex(lh+116+lp+ls,(int)ld); printf("\n"); return 1; }
    printf("ok chain-key same-build "); hex(got,gl); printf("\n"); return 0; } } }
 printf("ok chain-key "); hex(got,gl); printf("\n"); return 0; }
