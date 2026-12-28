# Preproject Natural Earth land points onto an orthographic disc.
import math,json,struct,sys
from math import radians as rad,cos,sin
features=json.load(open(sys.argv[1]))['features']
lines=[]
for f in features:
 g=f['geometry']
 for poly in ([g['coordinates']] if g['type']=='Polygon' else g['coordinates']):
  for ring in poly:
   lines.extend(zip(ring,ring[1:]))
lat0=rad(28)
points=[]
for i in range(172):
 lat=-89+i*1.04
 crossings=sorted(x+(lat-y)*(u-x)/(v-y) for ((x,y),(u,v)) in lines if (y>lat)!=(v>lat))
 l=rad(lat)
 for j in range(0,len(crossings)-1,2):
  step=1.04/cos(l)
  for k in range(math.ceil(crossings[j]/step),math.ceil(crossings[j+1]/step)):
   d=rad(k*step-42)
   z=sin(lat0)*sin(l)+cos(lat0)*cos(l)*cos(d)
   if z<.05:continue
   x=cos(l)*sin(d)
   y=sin(lat0)*cos(l)*cos(d)-cos(lat0)*sin(l)
   points.append((x,y,z))
with open(sys.argv[2],'wb') as o:
 o.write(struct.pack('>i',len(points)))
 for x,y,z in points:o.write(struct.pack('>hhB',int(x*30000),int(y*30000),int(z*255)))
print(len(points))
