import javax.tools.ToolProvider;
import java.nio.file.*;
import java.util.*;
class Compile {
 public static void main(String[] args)throws Exception{
  var c=ToolProvider.getSystemJavaCompiler();
  if(c==null)throw new IllegalStateException("Java compiler unavailable");
  Files.createDirectories(Path.of("build/core"));
  var a=new ArrayList<String>(List.of("-encoding","UTF-8","-source","17","-target","17","-d","build/core"));
  try(var stream=Files.walk(Path.of("app/src/main/java/com/rankone/core"))){stream.filter(p->p.toString().endsWith(".java")).forEach(p->a.add(p.toString()));}
  a.add("tests/CoreTest.java");
  System.exit(c.run(null,System.out,System.err,a.toArray(String[]::new)));
 }
}
