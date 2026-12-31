/*
 * Copyright 2026 HM Revenue & Customs
 *
 * Licensed under the Apache License, Version 2.0 (the "License");
 * you may not use this file except in compliance with the License.
 * You may obtain a copy of the License at
 *
 *     http://www.apache.org/licenses/LICENSE-2.0
 *
 * Unless required by applicable law or agreed to in writing, software
 * distributed under the License is distributed on an "AS IS" BASIS,
 * WITHOUT WARRANTIES OR CONDITIONS OF ANY KIND, either express or implied.
 * See the License for the specific language governing permissions and
 * limitations under the License.
 */

package v1.createTestCisDeductions.fixture

import play.api.libs.json.{JsValue, Json}
import v1.createTestCisDeductions.model.request.{CreateTestCisDeductionsRequestBody, PeriodData}

object CreateTestCisDeductionsFixture {

  val requestBodyModel: CreateTestCisDeductionsRequestBody = CreateTestCisDeductionsRequestBody(
    contractorName = "ABC Ltd",
    employerRef = "123/AB56797",
    periodData = Seq(
      PeriodData(
        deductionFromDate = "2026-04-06",
        deductionToDate = "2026-05-05",
        deductionAmount = Some(BigDecimal("420.99")),
        costOfMaterials = Some(BigDecimal("150.99")),
        grossAmountPaid = Some(BigDecimal("2250.99"))
      ),
      PeriodData(
        deductionFromDate = "2026-05-06",
        deductionToDate = "2026-06-05",
        deductionAmount = Some(BigDecimal("380.99")),
        costOfMaterials = Some(BigDecimal("120.99")),
        grossAmountPaid = Some(BigDecimal("2022.99"))
      )
    )
  )

  val mtdRequestBodyJson: JsValue = Json.parse(
    """
      |{
      |  "contractorName": "ABC Ltd",
      |  "employerRef": "123/AB56797",
      |  "periodData": [
      |    {
      |      "deductionFromDate": "2026-04-06",
      |      "deductionToDate": "2026-05-05",
      |      "deductionAmount": 420.99,
      |      "costOfMaterials": 150.99,
      |      "grossAmountPaid": 2250.99
      |    },
      |    {
      |      "deductionFromDate": "2026-05-06",
      |      "deductionToDate": "2026-06-05",
      |      "deductionAmount": 380.99,
      |      "costOfMaterials": 120.99,
      |      "grossAmountPaid": 2022.99
      |    }
      |  ]
      |}
    """.stripMargin
  )

  val downstreamRequestBodyJson: JsValue = mtdRequestBodyJson

}
