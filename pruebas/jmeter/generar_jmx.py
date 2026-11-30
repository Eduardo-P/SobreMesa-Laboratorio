"""Genera sobremesa.jmx (Apache JMeter 5.6.3) para G08.

Un plan con tres grupos de hilos (G1, G2, G3) cuyo número de hilos, rampa, retardo y duración se pasan como
propiedades (-J). Así un solo .jmx cubre los cuatro escenarios: carga, estrés, pico y estabilidad
(ver ejecutar.sh). Cada usuario virtual entra una vez a una mesa (alias + PIN) y luego repite:
4 x T1 "Consultar estado" (GET /c/estado) y T2 "Marcar" + "Desmarcar" un ítem compartible elegido al azar.
"""
from xml.sax.saxutils import escape


def prop(nombre, valor, tipo="stringProp"):
    return '<%s name="%s">%s</%s>' % (tipo, nombre, escape(str(valor)), tipo)


def http(nombre, metodo, ruta, params=(), aserciones="", extractores=""):
    args = "".join(
        '<elementProp name="%s" elementType="HTTPArgument">%s%s%s%s</elementProp>' % (
            n, prop("Argument.name", n), prop("Argument.value", v), prop("Argument.metadata", "="),
            prop("HTTPArgument.always_encode", "true", "boolProp"))
        for n, v in params)
    return f'''
        <HTTPSamplerProxy guiclass="HttpTestSampleGui" testclass="HTTPSamplerProxy" testname="{escape(nombre)}">
          <elementProp name="HTTPsampler.Arguments" elementType="Arguments"><collectionProp name="Arguments.arguments">{args}</collectionProp></elementProp>
          {prop("HTTPSampler.path", ruta)}
          {prop("HTTPSampler.method", metodo)}
          {prop("HTTPSampler.follow_redirects", "true", "boolProp")}
          {prop("HTTPSampler.use_keepalive", "true", "boolProp")}
          {prop("HTTPSampler.postBodyRaw", "false", "boolProp")}
        </HTTPSamplerProxy>
        <hashTree>{aserciones}{extractores}</hashTree>'''


def asercion_texto(nombre, texto):
    return f'''
          <ResponseAssertion guiclass="AssertionGui" testclass="ResponseAssertion" testname="{escape(nombre)}">
            <collectionProp name="Asserion.test_strings"><stringProp name="t1">{escape(texto)}</stringProp></collectionProp>
            {prop("Assertion.custom_message", "")}
            {prop("Assertion.test_field", "Assertion.response_data")}
            {prop("Assertion.assume_success", "false", "boolProp")}
            {prop("Assertion.test_type", "2", "intProp")}
          </ResponseAssertion>
          <hashTree/>'''


def asercion_codigo(codigo="200"):
    return f'''
          <ResponseAssertion guiclass="AssertionGui" testclass="ResponseAssertion" testname="Código {codigo}">
            <collectionProp name="Asserion.test_strings"><stringProp name="c1">{codigo}</stringProp></collectionProp>
            {prop("Assertion.custom_message", "")}
            {prop("Assertion.test_field", "Assertion.response_code")}
            {prop("Assertion.assume_success", "false", "boolProp")}
            {prop("Assertion.test_type", "8", "intProp")}
          </ResponseAssertion>
          <hashTree/>'''


EXTRACTOR_CSRF = f'''
          <RegexExtractor guiclass="RegexExtractorGui" testclass="RegexExtractor" testname="Token CSRF">
            {prop("RegexExtractor.useHeaders", "false")}
            {prop("RegexExtractor.refname", "csrf")}
            {prop("RegexExtractor.regex", 'name="_csrf" value="([^"]+)"')}
            {prop("RegexExtractor.template", "$1$")}
            {prop("RegexExtractor.default", "SIN_CSRF")}
            {prop("RegexExtractor.match_number", "1")}
          </RegexExtractor>
          <hashTree/>'''

EXTRACTOR_ITEM = f'''
          <JSONPostProcessor guiclass="JSONPostProcessorGui" testclass="JSONPostProcessor" testname="Ítem al azar">
            {prop("JSONPostProcessor.referenceNames", "item")}
            {prop("JSONPostProcessor.jsonPathExprs", "$.items[*].id")}
            {prop("JSONPostProcessor.match_numbers", "0")}
            {prop("JSONPostProcessor.defaultValues", "0")}
          </JSONPostProcessor>
          <hashTree/>'''


def grupo(g):
    p = lambda n, d: "${__P(%s_%s,%s)}" % (g, n, d)
    estado = http("T1 Consultar estado", "GET", "/c/estado", (),
                  asercion_codigo() + asercion_texto("Contiene saldoCentimos", "saldoCentimos"), EXTRACTOR_ITEM)
    return f'''
      <ThreadGroup guiclass="ThreadGroupGui" testclass="ThreadGroup" testname="{g} usuarios comensales">
        {prop("ThreadGroup.on_sample_error", "continue")}
        <elementProp name="ThreadGroup.main_controller" elementType="LoopController" guiclass="LoopControlPanel" testclass="LoopController">
          {prop("LoopController.continue_forever", "false", "boolProp")}
          {prop("LoopController.loops", "-1", "intProp")}
        </elementProp>
        {prop("ThreadGroup.num_threads", p("hilos", 0))}
        {prop("ThreadGroup.ramp_time", p("rampa", 1))}
        {prop("ThreadGroup.scheduler", "true", "boolProp")}
        {prop("ThreadGroup.duration", p("duracion", 60))}
        {prop("ThreadGroup.delay", p("retardo", 0))}
        {prop("ThreadGroup.same_user_on_next_iteration", "true", "boolProp")}
      </ThreadGroup>
      <hashTree>
        <OnceOnlyController guiclass="OnceOnlyControllerGui" testclass="OnceOnlyController" testname="Ingreso a la mesa (una vez)"/>
        <hashTree>
          {http("Ingreso GET /m/token", "GET", "/m/${token}", (), asercion_codigo() + asercion_texto("Pantalla de entrada", "entrada-pin"), EXTRACTOR_CSRF)}
          {http("Ingreso POST unirse", "POST", "/m/${token}/unirse",
                (("alias", "v${__threadNum}-${__Random(1000,9999)}"), ("pin", "${pin}"), ("_csrf", "${csrf}")),
                asercion_codigo() + asercion_texto("Entró a su cuenta", "cuenta-mi-parte"))}
        </hashTree>
        <LoopController guiclass="LoopControlPanel" testclass="LoopController" testname="4 consultas de estado">
          {prop("LoopController.continue_forever", "true", "boolProp")}
          {prop("LoopController.loops", "4")}
        </LoopController>
        <hashTree>{estado}
        </hashTree>
        {http("T2 Marcar ítem", "POST", "/c/items/${item}/marcar", (("_csrf", "${csrf}"),), asercion_codigo())}
        {http("T2 Desmarcar ítem", "POST", "/c/items/${item}/desmarcar", (("_csrf", "${csrf}"),), asercion_codigo())}
      </hashTree>'''


plan = f'''<?xml version="1.0" encoding="UTF-8"?>
<jmeterTestPlan version="1.2" properties="5.0" jmeter="5.6.3">
  <hashTree>
    <TestPlan guiclass="TestPlanGui" testclass="TestPlan" testname="SobreMesa G08">
      {prop("TestPlan.comments", "T1 GET /c/estado y T2 POST marcar/desmarcar; escenarios por propiedades (ver ejecutar.sh)")}
      {prop("TestPlan.functional_mode", "false", "boolProp")}
      {prop("TestPlan.serialize_threadgroups", "false", "boolProp")}
      <elementProp name="TestPlan.user_defined_variables" elementType="Arguments"><collectionProp name="Arguments.arguments"/></elementProp>
    </TestPlan>
    <hashTree>
      <ConfigTestElement guiclass="HttpDefaultsGui" testclass="ConfigTestElement" testname="Valores por defecto HTTP">
        <elementProp name="HTTPsampler.Arguments" elementType="Arguments"><collectionProp name="Arguments.arguments"/></elementProp>
        {prop("HTTPSampler.domain", "${__P(host,localhost)}")}
        {prop("HTTPSampler.port", "${__P(puerto,8080)}")}
        {prop("HTTPSampler.protocol", "http")}
        {prop("HTTPSampler.connect_timeout", "5000")}
        {prop("HTTPSampler.response_timeout", "10000")}
        {prop("HTTPSampler.implementation", "HttpClient4")}
      </ConfigTestElement>
      <hashTree/>
      <CookieManager guiclass="CookiePanel" testclass="CookieManager" testname="Gestor de cookies">
        <collectionProp name="CookieManager.cookies"/>
        {prop("CookieManager.clearEachIteration", "false", "boolProp")}
        {prop("CookieManager.controlledByThreadGroup", "false", "boolProp")}
      </CookieManager>
      <hashTree/>
      <CSVDataSet guiclass="TestBeanGUI" testclass="CSVDataSet" testname="Mesas (token, PIN)">
        {prop("filename", "${__P(mesas,mesas.csv)}")}
        {prop("fileEncoding", "UTF-8")}
        {prop("variableNames", "token,pin")}
        {prop("ignoreFirstLine", "true", "boolProp")}
        {prop("delimiter", ",")}
        {prop("quotedData", "false", "boolProp")}
        {prop("recycle", "true", "boolProp")}
        {prop("stopThread", "false", "boolProp")}
        {prop("shareMode", "shareMode.all")}
      </CSVDataSet>
      <hashTree/>
      <UniformRandomTimer guiclass="UniformRandomTimerGui" testclass="UniformRandomTimer" testname="Pausa 0,5 a 1,5 s">
        {prop("ConstantTimer.delay", "500")}
        {prop("RandomTimer.range", "1000.0", "doubleProp") if False else '<stringProp name="RandomTimer.range">1000</stringProp>'}
      </UniformRandomTimer>
      <hashTree/>
      <HeaderManager guiclass="HeaderPanel" testclass="HeaderManager" testname="Cabeceras">
        <collectionProp name="HeaderManager.headers">
          <elementProp name="" elementType="Header">{prop("Header.name", "Accept-Language")}{prop("Header.value", "es-PE")}</elementProp>
        </collectionProp>
      </HeaderManager>
      <hashTree/>
      {grupo("g1")}
      {grupo("g2")}
      {grupo("g3")}
    </hashTree>
  </hashTree>
</jmeterTestPlan>
'''
open("sobremesa.jmx", "w", encoding="utf-8", newline="\n").write(plan)
print("sobremesa.jmx generado")
