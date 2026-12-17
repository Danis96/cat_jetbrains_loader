import Vision
import CoreImage
import Foundation
let a=CommandLine.arguments
let h=VNImageRequestHandler(url:URL(fileURLWithPath:a[1]))
let r=VNGenerateForegroundInstanceMaskRequest()
try h.perform([r])
let o=r.results!.first!
print("instances",o.allInstances.count)
let b=try o.generateMaskedImage(ofInstances:o.allInstances,from:h,croppedToInstancesExtent:false)
try CIContext().writePNGRepresentation(of:CIImage(cvPixelBuffer:b),to:URL(fileURLWithPath:a[2]),format:.RGBA8,colorSpace:CGColorSpace(name:CGColorSpace.sRGB)!)
