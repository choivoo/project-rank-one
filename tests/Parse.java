import javax.tools.*;import com.sun.source.util.JavacTask;import java.nio.file.*;import java.util.*;
class Parse {
 public static void main(String[] args)throws Exception{
  var compiler=ToolProvider.getSystemJavaCompiler();var collector=new DiagnosticCollector<JavaFileObject>();
  try(var fm=compiler.getStandardFileManager(collector,null,null);var stream=Files.walk(Path.of("app/src/main/java"))){
   var files=stream.filter(p->p.toString().endsWith(".java")).toList();
   JavacTask task=(JavacTask)compiler.getTask(null,fm,collector,List.of("-proc:none"),null,fm.getJavaFileObjectsFromPaths(files));
   for(var ignored:task.parse()){}
   var errors=collector.getDiagnostics().stream().filter(d->d.getKind()==Diagnostic.Kind.ERROR).toList();
   errors.forEach(System.out::println);
   System.out.println("Java syntax parsed: "+files.size()+" files, "+errors.size()+" errors");
   if(!errors.isEmpty())System.exit(1);
  }
 }
}
