import AppKit
import CoreImage
let P:[[(Double,Double)]]=[
[(85,640),(80,560),(130,515),(200,530),(300,590),(400,690),(520,800),(620,770),(720,750),(850,770),(930,720),(1040,570),(1150,470),(1240,425),(1300,470),(1320,600),(1325,780),(1400,920),(1435,1050),(1420,1200),(1370,1330),(1280,1440),(1130,1530),(1080,1640),(960,1740),(830,1795),(700,1760),(580,1690),(480,1590),(330,1520),(220,1430),(160,1300),(110,1170),(100,1040),(130,940),(110,860),(95,760)],
[(222,212),(250,204),(290,214),(350,255),(430,325),(500,350),(600,348),(680,335),(740,270),(800,205),(850,183),(882,200),(886,290),(872,400),(850,480),(880,555),(888,640),(872,720),(835,785),(765,835),(680,878),(600,897),(520,882),(440,850),(370,815),(315,765),(285,700),(286,590),(298,495),(265,430),(230,330),(214,250)]]
let ang=[6.6,2.5], bright=[0.0,0.0], con=[1.05,1.0], sat=[1.2,0.75]
let edge=[34.0,21.0], pad=[90.0,70.0]
let names=["hani","irina"]
let cs=CGColorSpace(name:CGColorSpace.sRGB)!
func ctx(_ w:Int,_ h:Int)->CGContext{let c=CGContext(data:nil,width:w,height:h,bitsPerComponent:8,bytesPerRow:0,space:cs,bitmapInfo:CGImageAlphaInfo.premultipliedLast.rawValue)!;c.interpolationQuality = .high;return c}
func save(_ i:CGImage,_ f:String){try! NSBitmapImageRep(cgImage:i).representation(using:.png,properties:[:])!.write(to:URL(fileURLWithPath:f))}
var out:[CGImage]=[]
for k in 0..<2{
 var p=P[k]
 for _ in 0..<2{var q:[(Double,Double)]=[];for i in 0..<p.count{let a=p[i],b=p[(i+1)%p.count];q.append((a.0*0.8+b.0*0.2,a.1*0.8+b.1*0.2));q.append((a.0*0.2+b.0*0.8,a.1*0.2+b.1*0.8))};p=q}
 let m=ctx(1500,2000);m.setFillColor(gray:1,alpha:1)
 m.beginPath();m.addLines(between:p.map{CGPoint(x:$0.0,y:2000-$0.1)});m.closePath();m.fillPath()
 let src=CIImage(contentsOf:URL(fileURLWithPath:"fg\(k+1).png"))!
 let mask=CIImage(cgImage:m.makeImage()!).applyingGaussianBlur(sigma:3)
 var im=src.applyingFilter("CIColorControls",parameters:["inputBrightness":bright[k],"inputContrast":con[k],"inputSaturation":sat[k]])
 if k==1{im=im.applyingFilter("CIColorMatrix",parameters:["inputRVector":CIVector(x:0.86,y:0,z:0,w:0),"inputGVector":CIVector(x:0,y:0.98,z:0,w:0),"inputBVector":CIVector(x:0,y:0,z:1.3,w:0)])
  im=im.applyingFilter("CIToneCurve",parameters:["inputPoint0":CIVector(x:0,y:0),"inputPoint1":CIVector(x:0.13,y:0.08),"inputPoint2":CIVector(x:0.27,y:0.42),"inputPoint3":CIVector(x:0.55,y:0.8),"inputPoint4":CIVector(x:1,y:1)])}
 im=im.applyingFilter("CIBlendWithAlphaMask",parameters:["inputBackgroundImage":CIImage.empty(),"inputMaskImage":mask])
 let a=ang[k] * -1 * Double.pi/180 
 let t=CGAffineTransform(rotationAngle:a)
 let r=p.map{CGPoint(x:$0.0,y:2000-$0.1).applying(t)}
 let x0=r.map{$0.x}.min()!,x1=r.map{$0.x}.max()!,y0=r.map{$0.y}.min()!,y1=r.map{$0.y}.max()!
 let s=max(x1-x0,y1-y0)+pad[k], rect=CGRect(x:(x0+x1-s)/2,y:(y0+y1-s)/2,width:s,height:s)
 let cut=im
 let white=cut.applyingFilter("CIMorphologyMaximum",parameters:["inputRadius":edge[k]]).applyingGaussianBlur(sigma:4).applyingFilter("CIColorMatrix",parameters:["inputRVector":CIVector(x:0,y:0,z:0,w:1),"inputGVector":CIVector(x:0,y:0,z:0,w:0.97),"inputBVector":CIVector(x:0,y:0,z:0,w:0.92)])
 im=cut.composited(over:white)
 let g=CIContext().createCGImage(im.transformed(by:t),from:rect)!
 let c=ctx(256,256);c.draw(g,in:CGRect(x:0,y:0,width:256,height:256));let h=c.makeImage()!
 save(h,"\(names[k]).png");out.append(h)
}
let c=ctx(1100,560)
c.setFillColor(CGColor(srgbRed:0.17,green:0.18,blue:0.19,alpha:1));c.fill(CGRect(x:0,y:0,width:550,height:560))
c.setFillColor(CGColor(srgbRed:0.97,green:0.97,blue:0.98,alpha:1));c.fill(CGRect(x:550,y:0,width:550,height:560))
for k in 0..<2{for j in 0..<2{var x=Double(j*550+10);for z in [256.0,96,48,32,20]{c.draw(out[k],in:CGRect(x:x,y:Double(290-k*280),width:z,height:z));x+=z+14}}}
save(c.makeImage()!,"sheet.png")
